package online.shop.Controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import online.shop.DTOs.OrderDtos.*;
import online.shop.DTOs.RequestDtos.*;
import online.shop.DTOs.ReviewDtos;
import online.shop.Services.OrderService;
import online.shop.Services.RequestService;
import online.shop.Services.ReviewService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;
    private final RequestService requestService;
    private final ReviewService reviewService;

    @PostMapping
    public ResponseEntity<OrderDto> place(@AuthenticationPrincipal UserDetails ud,
                                          @Valid @RequestBody PlaceOrderRequest req) {
        return ResponseEntity.ok(orderService.placeOrder(ud.getUsername(), req));
    }

    @GetMapping
    public ResponseEntity<List<OrderDto>> myOrders(@AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(orderService.myOrders(ud.getUsername()));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<OrderDto> cancelOrder(@AuthenticationPrincipal UserDetails ud, @PathVariable UUID id) {
        return ResponseEntity.ok(orderService.cancelOrder(ud.getUsername(), id));
    }

    public record RefundRequest(String reason) {}

    @PostMapping("/{id}/refund")
    public ResponseEntity<OrderDto> requestRefund(@AuthenticationPrincipal UserDetails ud, @PathVariable UUID id, @RequestBody RefundRequest req) {
        return ResponseEntity.ok(orderService.requestRefund(ud.getUsername(), id, req.reason()));
    }

    @PatchMapping("/{id}/cancel-refund")
    public ResponseEntity<OrderDto> cancelRefund(@AuthenticationPrincipal UserDetails ud, @PathVariable UUID id) {
        return ResponseEntity.ok(orderService.cancelRefundRequest(ud.getUsername(), id));
    }

    @PostMapping("/requests")
    public ResponseEntity<Void> createRequest(@AuthenticationPrincipal UserDetails ud, @RequestBody CreateRequestDto req) {
        requestService.createRequest(ud.getUsername(), req);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/requests")
    public ResponseEntity<List<RequestDto>> myRequests(@AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(requestService.getMyRequests(ud.getUsername()));
    }

    @PostMapping("/requests/{id}/reply")
    public ResponseEntity<Void> replyToRequest(@AuthenticationPrincipal UserDetails ud, @PathVariable UUID id, @RequestBody ReplyRequestDto req) {
        requestService.customerReply(ud.getUsername(), id, req.message());
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/requests/{id}/read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal UserDetails ud, @PathVariable UUID id) {
        requestService.customerMarkAsRead(ud.getUsername(), id);
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/requests/read-all")
    public ResponseEntity<Void> markAllRead(@AuthenticationPrincipal UserDetails ud) {
        requestService.markAllAsRead(ud.getUsername(), "CUSTOMER");
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/requests/{id}/close")
    public ResponseEntity<Void> closeRequest(@AuthenticationPrincipal UserDetails ud, @PathVariable UUID id) {
        requestService.customerCloseRequest(ud.getUsername(), id);
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Void> marksAllRead(@AuthenticationPrincipal UserDetails ud) {
        orderService.markOrdersAsRead(ud.getUsername());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/reviews/my")
    public ResponseEntity<List<ReviewDtos.CustomerReviewDto>> getMyReviews(@AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(reviewService.getMyReviews(ud.getUsername()));
    }

    @GetMapping("/reviews/unread-count")
    public ResponseEntity<Long> getUnreadCount(@AuthenticationPrincipal UserDetails ud) {
        return ResponseEntity.ok(reviewService.countUnreadReplies(ud.getUsername()));
    }

    @PatchMapping("/reviews/read-all")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal UserDetails ud) {
        reviewService.markRepliesAsSeen(ud.getUsername());
        return ResponseEntity.ok().build();
    }
}
