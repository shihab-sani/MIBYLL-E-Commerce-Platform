package online.shop.Listeners;

import lombok.RequiredArgsConstructor;
import online.shop.Entity.*;
import online.shop.Events.*;
import online.shop.Repositories.UserRepository;
import online.shop.Services.EmailService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

@Component
@RequiredArgsConstructor
public class NotificationListener {
    private final EmailService emailService;
    private final UserRepository userRepository;

    private String getAdminEmail() {
        return userRepository.findFirstByRole(Role.ROLE_ADMIN)
                .map(User::getEmail)
                .orElse("admin@yourstore.com");
    }

    // ========== ORDER NOTIFICATIONS ==========

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNewOrder(NewOrderEvent event) {
        Order order = event.order();
        emailService.sendEmail(getAdminEmail(),
                "New Order Placed: #" + order.getOrderNumber(),
                "<p>A new order has been placed by " + HtmlUtils.htmlEscape(order.getUser().getFullName()) + ".</p>");
        emailService.sendEmail(order.getUser().getEmail(),
                "Your Mibyll Order Confirmation",
                "<p>Thank you for your order #" + order.getOrderNumber() + "!</p>");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderStatusChanged(OrderStatusChangedEvent event) {
        Order order = event.order();
        emailService.sendEmail(order.getUser().getEmail(),
                "Your Order #" + order.getOrderNumber() + " is now " + order.getStatus(),
                "<p>Your order status has been updated to <strong>" + order.getStatus() + "</strong>.</p>");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCancelled(OrderCancelledEvent event) {
        Order order = event.order();
        emailService.sendEmail(getAdminEmail(),
                "Order Cancelled: #" + order.getOrderNumber(),
                "<p>Order #" + order.getOrderNumber() + " was cancelled.</p>");
        emailService.sendEmail(order.getUser().getEmail(),
                "Your Order Has Been Cancelled",
                "<p>Your order #" + order.getOrderNumber() + " has been cancelled.</p>");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRefundRequested(RefundRequestedEvent event) {
        Order order = event.order();
        emailService.sendEmail(getAdminEmail(),
                "Refund Requested for Order #" + order.getOrderNumber(),
                "<p>A refund has been requested. Reason: " + HtmlUtils.htmlEscape(order.getRefundReason()) + "</p>");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRefundStatusUpdated(RefundStatusUpdatedEvent event) {
        Order order = event.order();
        String status = order.isRefundApproved() ? "Approved" : "Rejected";
        emailService.sendEmail(order.getUser().getEmail(),
                "Your Refund Request has been " + status,
                "<p>The status of your refund for order #" + order.getOrderNumber() + " is: <strong>" + status + "</strong>.</p>");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRefundCancelUpdated(RefundCancelEvent event) {
        Order order = event.order();
        emailService.sendEmail(order.getUser().getEmail(),
                "Refund Request Cancelled",
                "<p>You have successfully cancelled your refund request for order #" + order.getOrderNumber() + ".</p>" +
                        "<p>You can request a refund again within <strong>2 days</strong> (if previously rejected) or <strong>3 days</strong> from delivery.</p>");
    }

    // ========== INQUIRY NOTIFICATIONS ==========

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNewInquiry(NewInquiryEvent event) {
        CustomerRequest request = event.request();

        // ✅ FIX: Escape ONLY when building the HTML string, not before.
        String rawMessage = request.getMessages().isEmpty() ? "" : request.getMessages().get(0).getMessage();
        String escapedMessage = HtmlUtils.htmlEscape(rawMessage);

        emailService.sendEmail(getAdminEmail(),
                "New Inquiry for " + HtmlUtils.htmlEscape(request.getProduct().getName()),
                "<p>New inquiry from " + HtmlUtils.htmlEscape(request.getUser().getFullName()) + ":</p>" +
                        "<p><em>\"" + escapedMessage + "\"</em></p>");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInquiryReplied(InquiryRepliedEvent event) {
        CustomerRequest request = event.request();
        emailService.sendEmail(request.getUser().getEmail(),
                "Reply to your inquiry about " + HtmlUtils.htmlEscape(request.getProduct().getName()),
                "<p>You have a new reply from the Mibyll team.</p>");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCloseInquiry(CloseInquiryEvent event) {
        CustomerRequest request = event.request();
        emailService.sendEmail(request.getUser().getEmail(),
                "Your Inquiry has been Closed",
                "<p>Your inquiry regarding <strong>" + HtmlUtils.htmlEscape(request.getProduct().getName()) + "</strong> has been marked as closed.</p>" +
                        "<p>If you need further assistance, please send a new inquiry from the product page.</p>");
    }

    // ========== REVIEW NOTIFICATIONS ==========

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onNewReview(NewReviewEvent event) {
        ProductReview review = event.review();
        emailService.sendEmail(getAdminEmail(),
                "New Review on " + HtmlUtils.htmlEscape(review.getProduct().getName()),
                "<p>" + HtmlUtils.htmlEscape(review.getUser().getFullName()) + " left a " + review.getRating() + "-star review.</p>");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReviewReplied(ReviewRepliedEvent event) {
        ProductReview review = event.review();
        emailService.sendEmail(review.getUser().getEmail(),
                "Reply to your review on " + HtmlUtils.htmlEscape(review.getProduct().getName()),
                "<p>The Mibyll team has replied to your review.</p>");
    }
}
