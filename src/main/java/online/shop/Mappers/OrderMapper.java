package online.shop.Mappers;

import online.shop.DTOs.OrderDtos;
import online.shop.Entity.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class OrderMapper {
    public OrderDtos.OrderDto toDto(Order o) {
        List<OrderDtos.OrderItemDto> items = o.getItems().stream().map(i -> new OrderDtos.OrderItemDto(
                i.getId(),
                i.getProduct() != null ? i.getProduct().getId() : null,
                i.getProductName(),
                i.getImageUrl(),
                i.getUnitPrice(),
                i.getQuantity(),
                i.getSubtotal(),
                i.getSize(),
                i.getVariantName()
        )).toList();

        List<OrderDtos.OrderRefundLogDto> logs = o.getRefundLogs().stream()
                .map(l -> new OrderDtos.OrderRefundLogDto(l.getId(), l.getAction(), l.getReason(), l.getCreatedAt()))
                .toList();

        return new OrderDtos.OrderDto(
                o.getId(), o.getOrderNumber(), o.getTotalAmount(), o.getShippingCost(), o.getStatus(),
                o.getShippingAddress(), o.getPhone(), o.getPaymentMethod(),
                o.getCreatedAt(), o.getDeliveredAt(), items,
                o.getUser().getFullName(), o.getUser().getEmail(),
                o.getCountry(), o.getCity(), o.getZipCode(),
                o.isRefundRequested(), o.getRefundReason(), o.isRefundApproved(), o.isRefundRejected(), o.getRefundRejectionReason(),
                logs, o.getCancelReason(), o.isHasUnreadUpdate()
        );
    }
}
