package online.shop.Listeners;

import lombok.RequiredArgsConstructor;
import online.shop.Entity.*;
import online.shop.Events.*;
import online.shop.Repositories.UserRepository;
import online.shop.Services.EmailService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificationListener {
    private final EmailService emailService;
    private final UserRepository userRepository;

    // Helper to get the admin's email
    private String getAdminEmail() {
        return userRepository.findFirstByRole(Role.ROLE_ADMIN)
                .map(User::getEmail)
                .orElse("admin@yourstore.com"); // Fallback
    }

    // ========== ORDER NOTIFICATIONS ==========

    @EventListener
    public void onNewOrder(NewOrderEvent event) {
        Order order = event.order();
        // Notify Admin
        emailService.sendEmail(getAdminEmail(),
                "New Order Placed: #" + order.getOrderNumber(),
                "<p>A new order has been placed by " + order.getUser().getFullName() + ".</p>");
        // Notify Customer
        emailService.sendEmail(order.getUser().getEmail(),
                "Your Mibyll Order Confirmation",
                "<p>Thank you for your order #" + order.getOrderNumber() + "!</p>");
    }

    @EventListener
    public void onOrderStatusChanged(OrderStatusChangedEvent event) {
        Order order = event.order();
        emailService.sendEmail(order.getUser().getEmail(),
                "Your Order #" + order.getOrderNumber() + " is now " + order.getStatus(),
                "<p>Your order status has been updated to <strong>" + order.getStatus() + "</strong>.</p>");
    }

    @EventListener
    public void onOrderCancelled(OrderCancelledEvent event) {
        Order order = event.order();
        // Notify Admin
        emailService.sendEmail(getAdminEmail(),
                "Order Cancelled: #" + order.getOrderNumber(),
                "<p>Order #" + order.getOrderNumber() + " was cancelled.</p>");
        // Notify Customer
        emailService.sendEmail(order.getUser().getEmail(),
                "Your Order Has Been Cancelled",
                "<p>Your order #" + order.getOrderNumber() + " has been cancelled.</p>");
    }

    @EventListener
    public void onRefundRequested(RefundRequestedEvent event) {
        Order order = event.order();
        emailService.sendEmail(getAdminEmail(),
                "Refund Requested for Order #" + order.getOrderNumber(),
                "<p>A refund has been requested. Reason: " + order.getRefundReason() + "</p>");
    }

    @EventListener
    public void onRefundStatusUpdated(RefundStatusUpdatedEvent event) {
        Order order = event.order();
        String status = order.isRefundApproved() ? "Approved" : "Rejected";
        emailService.sendEmail(order.getUser().getEmail(),
                "Your Refund Request has been " + status,
                "<p>The status of your refund for order #" + order.getOrderNumber() + " is: <strong>" + status + "</strong>.</p>");
    }

    @EventListener
    public void onRefundCancelUpdated(RefundCancelEvent event) {
        Order order = event.order();
        emailService.sendEmail(order.getUser().getEmail(),
                "Refund Request Cancelled",
                "<p>You have successfully cancelled your refund request for order #" + order.getOrderNumber() + ".</p>" +
                        "<p>You can request a refund again within <strong>2 days</strong> (if previously rejected) or <strong>3 days</strong> from delivery.</p>");
    }

    // ========== INQUIRY (FEATURED PRODUCT) NOTIFICATIONS ==========

    @EventListener
    public void onNewInquiry(NewInquiryEvent event) {
        CustomerRequest request = event.request();
        // Get the first message string
        String messageText = request.getMessages().isEmpty() ? "" : request.getMessages().get(0).getMessage();

        emailService.sendEmail(getAdminEmail(),
                "New Inquiry for " + request.getProduct().getName(),
                "<p>New inquiry from " + request.getUser().getFullName() + ":</p><p><em>\"" + messageText + "\"</em></p>");
    }

    @EventListener
    public void onInquiryReplied(InquiryRepliedEvent event) {
        CustomerRequest request = event.request();
        emailService.sendEmail(request.getUser().getEmail(),
                "Reply to your inquiry about " + request.getProduct().getName(),
                "<p>You have a new reply from the Mibyll team.</p>");
    }

    @EventListener
    public void onCloseInquiry(CloseInquiryEvent event) {
        CustomerRequest request = event.request();
        emailService.sendEmail(request.getUser().getEmail(),
                "Your Inquiry has been Closed",
                "<p>Your inquiry regarding <strong>" + request.getProduct().getName() + "</strong> has been marked as closed.</p>" +
                        "<p>If you need further assistance, please send a new inquiry from the product page.</p>");
    }

    // ========== REVIEW NOTIFICATIONS ==========

    @EventListener
    public void onNewReview(NewReviewEvent event) {
        ProductReview review = event.review();
        emailService.sendEmail(getAdminEmail(),
                "New Review on " + review.getProduct().getName(),
                "<p>" + review.getUser().getFullName() + " left a " + review.getRating() + "-star review.</p>");
    }

    @EventListener
    public void onReviewReplied(ReviewRepliedEvent event) {
        ProductReview review = event.review();
        emailService.sendEmail(review.getUser().getEmail(),
                "Reply to your review on " + review.getProduct().getName(),
                "<p>The Mibyll team has replied to your review.</p>");
    }
}
