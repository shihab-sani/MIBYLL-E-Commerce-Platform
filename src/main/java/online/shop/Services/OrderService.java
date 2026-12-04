package online.shop.Services;

import lombok.RequiredArgsConstructor;
import online.shop.DTOs.OrderDtos.*;
import online.shop.Entity.*;
import online.shop.Events.*;
import online.shop.ExceptionsHandler.ApiException;
import online.shop.Mappers.OrderMapper;
import online.shop.Repositories.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartService cartService;
    private final SiteSettingsService siteSettingsService;
    private final OrderRefundLogRepository refundLogRepository;
    private final CartRepository cartRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final OrderMapper orderMapper;

    @Transactional
    public OrderDto placeOrder(String email, PlaceOrderRequest req) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> ApiException.notFound("User not found"));

        User admin = userRepository.findFirstByRole(Role.ROLE_ADMIN)
                .orElseThrow(() -> ApiException.notFound("Admin not found"));

        SiteSettings settings = siteSettingsService.get();
        Cart cart = cartService.getOrCreateCart(user);

        if (cart.getItems().isEmpty()) {
            throw ApiException.badRequest("Your cart is empty");
        }

        String adminCountry = admin.getCountry() != null ? admin.getCountry() : "BD";
        String adminCity = admin.getCity() != null ? admin.getCity() : "Dhaka";

        // ✅ FIX: Use the request's country/city (the checkout form) for both calculation and saving
        String reqCountry = req.country() != null ? req.country() : "BD";
        String reqCity = req.city() != null ? req.city() : "";

        BigDecimal localRate = settings.getLocalDeliveryCharge() != null ? settings.getLocalDeliveryCharge() : new BigDecimal("60");
        BigDecimal domesticRate = settings.getDomesticDeliveryCharge() != null ? settings.getDomesticDeliveryCharge() : new BigDecimal("120");
        BigDecimal internationalRate = settings.getInternationalDeliveryCharge() != null ? settings.getInternationalDeliveryCharge() : new BigDecimal("3500");

        BigDecimal shippingCost;
        if (!adminCountry.equalsIgnoreCase(reqCountry)) {
            shippingCost = internationalRate;
        } else if (!adminCity.equalsIgnoreCase(reqCity)) {
            shippingCost = domesticRate;
        } else {
            shippingCost = localRate;
        }

        Order order = Order.builder()
                .orderNumber("ORD-" + UUID.randomUUID().toString().split("-")[0].toUpperCase())
                .user(user)
                .shippingAddress(req.shippingAddress())
                .phone(req.phone())
                .paymentMethod(req.paymentMethod() == null ? "COD" : req.paymentMethod())
                .country(reqCountry) // ✅ Saved exactly what was requested
                .city(reqCity)       // ✅ Saved exactly what was requested
                .zipCode(req.zipCode())
                .shippingCost(shippingCost)
                .status(OrderStatus.PENDING)
                .build();

        BigDecimal itemsTotal = BigDecimal.ZERO;

        for (CartItem ci : cart.getItems()) {
            Product p = ci.getProduct();

            if (!p.isActive()) {
                throw ApiException.badRequest("Product " + p.getName() + " is no longer available.");
            }

            if (p.getStockQuantity() < ci.getQuantity()) {
                throw ApiException.badRequest("Insufficient stock for " + p.getName());
            }

            BigDecimal unitPrice = p.getFinalPrice();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(ci.getQuantity()));

            order.getItems().add(OrderItem.builder()
                    .order(order)
                    .product(p)
                    .productName(p.getName())
                    .imageUrl(p.getImages().isEmpty() ? null : p.getImages().getFirst().getImageUrl())
                    .unitPrice(unitPrice)
                    .quantity(ci.getQuantity())
                    .subtotal(subtotal)
                    .size(ci.getSize())
                    .variantName(ci.getVariantName())
                    .build());

            p.setStockQuantity(p.getStockQuantity() - ci.getQuantity());
            productRepository.save(p);

            itemsTotal = itemsTotal.add(subtotal);
        }

        order.setTotalAmount(itemsTotal.add(shippingCost));
        Order saved = orderRepository.save(order);

        cart.getItems().clear();
        cartRepository.save(cart);
        eventPublisher.publishEvent(new NewOrderEvent(saved));

        return orderMapper.toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> myOrders(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        return orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream().map(orderMapper::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderDto> allOrders(int page, int size) {
        return orderRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size))
                .stream().map(orderMapper::toDto).toList();
    }

    @Transactional
    public OrderDto updateStatus(UUID id, String status, String reason) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Order not found"));

        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.REFUNDED) {
            throw ApiException.badRequest("Cancelled or Refunded orders cannot be modified.");
        }

        OrderStatus newStatus = OrderStatus.valueOf(status.toUpperCase());

        if (newStatus == OrderStatus.DELIVERED && order.getDeliveredAt() == null) {
            order.setDeliveredAt(LocalDateTime.now());
        }

        // Rule: Cannot cancel if already Shipped or Delivered
        if (newStatus == OrderStatus.CANCELLED &&
                (order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED)) {
            throw ApiException.badRequest("Cannot cancel an order that is already Shipped or Delivered.");
        }

        // Rule: Cannot set to REFUNDED unless requested
        if (newStatus == OrderStatus.REFUNDED && !order.isRefundRequested()) {
            throw ApiException.badRequest("Cannot mark as refunded without a customer request.");
        }

        if (newStatus == OrderStatus.CANCELLED) {
            order.setCancelReason(reason);

            for (OrderItem item : order.getItems()) {
                if (item.getProduct() != null) {
                    Product p = item.getProduct();
                    p.setStockQuantity(p.getStockQuantity() + item.getQuantity());
                    productRepository.save(p);
                }
            }
        }

        order.setStatus(newStatus);
        order.setHasUnreadUpdate(true);
        eventPublisher.publishEvent(new OrderStatusChangedEvent(order));

        return orderMapper.toDto(orderRepository.save(order));
    }

    @Transactional
    public OrderDto cancelOrder(String email, UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));

        if (!order.getUser().getEmail().equalsIgnoreCase(email)) {
            throw ApiException.badRequest("Unauthorized");
        }

        if (order.getStatus() != OrderStatus.PENDING && order.getStatus() != OrderStatus.CONFIRMED) {
            throw ApiException.badRequest("Cannot cancel order at this stage");
        }

        // Restore stock
        for (OrderItem item : order.getItems()) {
            if (item.getProduct() != null) {
                Product p = item.getProduct();
                p.setStockQuantity(p.getStockQuantity() + item.getQuantity());
                productRepository.save(p);
            }
        }

        order.setStatus(OrderStatus.CANCELLED);
        eventPublisher.publishEvent(new OrderCancelledEvent(order));

        return orderMapper.toDto(orderRepository.save(order));
    }

    @Transactional
    public OrderDto requestRefund(String email, UUID orderId, String reason) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));

        if (!order.getUser().getEmail().equalsIgnoreCase(email)) throw ApiException.badRequest("Unauthorized");
        if (order.getStatus() != OrderStatus.DELIVERED) throw ApiException.badRequest("Only delivered orders can be refunded");
        if (order.isRefundRequested()) throw ApiException.badRequest("Refund already requested");
        if (order.isRefundApproved()) throw ApiException.badRequest("Refund already approved");

        // Check for rejection history to handle re-requests
        List<OrderRefundLog> logs = order.getRefundLogs();
        OrderRefundLog lastRejection = logs.stream()
                .filter(l -> "REJECTED".equals(l.getAction()))
                .max(java.util.Comparator.comparing(OrderRefundLog::getCreatedAt))
                .orElse(null);

        if (lastRejection != null) {
            long daysSinceRejection = java.time.Duration.between(lastRejection.getCreatedAt(), LocalDateTime.now()).toDays();
            if (daysSinceRejection >= 2) throw ApiException.badRequest("Refund re-request window (2 days) has expired");
        } else if (order.getDeliveredAt() != null) {
            long daysSinceDelivery = java.time.Duration.between(order.getDeliveredAt(), LocalDateTime.now()).toDays();
            if (daysSinceDelivery >= 3) throw ApiException.badRequest("Refund window (3 days) has expired");
        }

        order.setRefundRequested(true);
        order.setRefundReason(reason);
        order.setRefundRejected(false);
        order.setRefundRejectionReason(null);

        refundLogRepository.save(OrderRefundLog.builder().order(order).action("REQUESTED").reason(reason).build());
        eventPublisher.publishEvent(new RefundRequestedEvent(order));

        return orderMapper.toDto(orderRepository.save(order));
    }

    @Transactional
    public OrderDto approveRefund(UUID orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow(() -> ApiException.notFound("Order not found"));

        if (!order.isRefundRequested()) {
            throw ApiException.badRequest("No refund request exists for this order.");
        }
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw ApiException.badRequest("Only delivered orders can be refunded.");
        }

        order.setRefundApproved(true);
        order.setRefundRequested(false);
        order.setRefundRejected(false);
        order.setStatus(OrderStatus.REFUNDED);
        order.setHasUnreadUpdate(true);

        for (OrderItem item : order.getItems()) {
            if (item.getProduct() != null) {
                Product p = item.getProduct();
                p.setStockQuantity(p.getStockQuantity() + item.getQuantity());
                productRepository.save(p);
            }
        }

        OrderRefundLog log = OrderRefundLog.builder()
                .order(order)
                .action("APPROVED")
                .reason("Refund approved by admin")
                .build();
        refundLogRepository.save(log);
        eventPublisher.publishEvent(new RefundStatusUpdatedEvent(order));

        return orderMapper.toDto(orderRepository.save(order));
    }

    @Transactional
    public OrderDto rejectRefund(UUID orderId, String reason) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));

        if (!order.isRefundRequested()) {
            throw ApiException.badRequest("No refund request exists for this order.");
        }

        order.setRefundRequested(false);
        order.setRefundApproved(false);
        order.setRefundRejected(true);
        order.setRefundRejectionReason(reason);
        order.setHasUnreadUpdate(true);

        refundLogRepository.save(OrderRefundLog.builder().order(order).action("REJECTED").reason(reason).build());
        eventPublisher.publishEvent(new RefundStatusUpdatedEvent(order));

        return orderMapper.toDto(orderRepository.save(order));
    }

    @Transactional
    public OrderDto cancelRefundRequest(String email, UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order not found"));
        if (!order.getUser().getEmail().equalsIgnoreCase(email)) throw ApiException.badRequest("Unauthorized");
        if (order.isRefundApproved()) throw ApiException.badRequest("Cannot cancel an already approved refund");

        order.setRefundRequested(false);
        order.setRefundRejected(false);
        order.setRefundRejectionReason(null);

        refundLogRepository.save(OrderRefundLog.builder().order(order).action("CANCELLED").reason("Cancelled by customer").build());
        eventPublisher.publishEvent(new RefundCancelEvent(order));

        return orderMapper.toDto(orderRepository.save(order));
    }

    @Transactional
    public void markOrdersAsRead(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        List<Order> orders = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        boolean updated = false;
        for (Order o : orders) {
            if (o.isHasUnreadUpdate()) {
                o.setHasUnreadUpdate(false);
                updated = true;
            }
        }
        if (updated) orderRepository.saveAll(orders);
    }

    @Transactional(readOnly = true)
    public long countPendingOrders() {
        return orderRepository.countByStatus(OrderStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public long countRefundRequests() {
        return orderRepository.countByRefundRequestedTrue();
    }
}
