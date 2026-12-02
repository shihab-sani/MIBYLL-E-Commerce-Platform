package online.shop.Controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import lombok.RequiredArgsConstructor;
import online.shop.DTOs.CofferDtos;
import online.shop.DTOs.CustomerDtos.*;
import online.shop.DTOs.CategoryDtos.*;
import online.shop.DTOs.DashboardDto.*;
import online.shop.DTOs.BannerDtos.*;
import online.shop.DTOs.OrderDtos.*;
import online.shop.DTOs.ProductDtos.*;
import online.shop.DTOs.RequestDtos.*;
import online.shop.DTOs.ReviewDtos;
import online.shop.Entity.SiteSettings;
import online.shop.Services.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final ProductService productService;
    private final CategoryService categoryService;
    private final OrderService orderService;
    private final AdminService adminService;
    private final BannerService bannerService;
    private final AuditService auditService;
    private final SiteSettingsService siteSettingsService;
    private final RequestService requestService;
    private final CofferService cofferService;
    private final ReviewService reviewService;

    /* ---------------- DASHBOARD ---------------- */

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardResponse> dashboard() {
        return ResponseEntity.ok(adminService.getDashboard());
    }

    /* ============================================================
       PRODUCTS
       ============================================================ */

    @GetMapping("/products")                                        // <-- RESTORED
    public ResponseEntity<List<ProductDto>> allProducts() {
        return ResponseEntity.ok(productService.adminListAll());
    }

    @PostMapping("/products")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<ProductDto> createProduct(@AuthenticationPrincipal UserDetails ud,
                                                    @Valid @RequestBody ProductRequest req) {
        ProductDto created = productService.create(req);
        auditService.log(ud.getUsername(), roleOf(ud), "PRODUCT_CREATED", "PRODUCT",
                String.valueOf(created.id()), created.name());
        return ResponseEntity.ok(created);
    }

    @PutMapping("/products/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<ProductDto> updateProduct(@AuthenticationPrincipal UserDetails ud,
                                                    @PathVariable UUID id,
                                                    @Valid @RequestBody ProductRequest req) {
        ProductDto updated = productService.update(id, req);
        auditService.log(ud.getUsername(), roleOf(ud), "PRODUCT_UPDATED", "PRODUCT",
                String.valueOf(id), updated.name());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/products/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<Void> deleteProduct(@AuthenticationPrincipal UserDetails ud,
                                              @PathVariable UUID id) {
        productService.delete(id);
        auditService.log(ud.getUsername(), roleOf(ud), "PRODUCT_DELETED", "PRODUCT",
                String.valueOf(id), null);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/products/{id}/price")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<ProductDto> updatePrice(@AuthenticationPrincipal UserDetails ud,
                                                  @PathVariable UUID id,
                                                  @Valid @RequestBody PriceUpdateRequest req) {
        ProductDto updated = productService.updatePrice(id, req.price());
        auditService.log(ud.getUsername(), roleOf(ud), "PRODUCT_PRICE_UPDATED", "PRODUCT",
                String.valueOf(id), "New price: " + req.price());
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/products/{id}/discount")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<ProductDto> updateDiscount(@AuthenticationPrincipal UserDetails ud,
                                                     @PathVariable UUID id,
                                                     @Valid @RequestBody DiscountUpdateRequest req) {
        ProductDto updated = productService.updateDiscount(id, req.discountPercent());
        auditService.log(ud.getUsername(), roleOf(ud), "PRODUCT_DISCOUNT_UPDATED", "PRODUCT",
                String.valueOf(id), "New discount: " + req.discountPercent() + "%");
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/products/{id}/stock")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<ProductDto> updateStock(@AuthenticationPrincipal UserDetails ud,
                                                  @PathVariable UUID id,
                                                  @Valid @RequestBody StockUpdateRequest req) {
        ProductDto updated = productService.updateStock(id, req.stockQuantity());
        auditService.log(ud.getUsername(), roleOf(ud), "PRODUCT_STOCK_UPDATED", "PRODUCT",
                String.valueOf(id), "New stock: " + req.stockQuantity());
        return ResponseEntity.ok(updated);
    }

    /* ============================================================
       CATEGORIES
       ============================================================ */

    @PostMapping("/categories")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<CategoryDto> createCategory(@AuthenticationPrincipal UserDetails ud,
                                                      @Valid @RequestBody CategoryRequest req) {
        CategoryDto created = categoryService.create(req);
        auditService.log(ud.getUsername(), roleOf(ud), "CATEGORY_CREATED", "CATEGORY",
                String.valueOf(created.id()), created.name());
        return ResponseEntity.ok(created);
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<CategoryDto> updateCategory(@AuthenticationPrincipal UserDetails ud,
                                                      @PathVariable UUID id,
                                                      @Valid @RequestBody CategoryRequest req) {
        CategoryDto updated = categoryService.update(id, req);
        auditService.log(ud.getUsername(), roleOf(ud), "CATEGORY_UPDATED", "CATEGORY",
                String.valueOf(id), updated.name());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/categories/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<Void> deleteCategory(@AuthenticationPrincipal UserDetails ud,
                                               @PathVariable UUID id) {
        categoryService.delete(id);
        auditService.log(ud.getUsername(), roleOf(ud), "CATEGORY_DELETED", "CATEGORY",
                String.valueOf(id), null);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/categories/{id}/move")
    public ResponseEntity<Void> moveCategory(@AuthenticationPrincipal UserDetails ud,
                                             @PathVariable UUID id,
                                             @RequestParam int direction) {
        categoryService.move(id, direction);
        auditService.log(ud.getUsername(), roleOf(ud), "CATEGORY_MOVED", "CATEGORY", String.valueOf(id), "direction=" + direction);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/categories/featured-available")
    public ResponseEntity<List<CategoryDto>> getFeaturedAvailableCategories() {
        return ResponseEntity.ok(categoryService.getFeaturedAvailableCategories());
    }

    @GetMapping("/categories/normal-available") // <-- Added /categories
    public ResponseEntity<List<CategoryDto>> getNormalAvailableCategories() {
        return ResponseEntity.ok(categoryService.getCategoriesWithNormalProducts());
    }

    /* ============================================================
       ORDERS
       ============================================================ */

    @GetMapping("/orders")
    public ResponseEntity<List<OrderDto>> allOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") @Max(100) int size) {
        return ResponseEntity.ok(orderService.allOrders(page, size));
    }

    @PatchMapping("/orders/{id}/status")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<OrderDto> updateOrderStatus(@AuthenticationPrincipal UserDetails ud,
                                                      @PathVariable UUID id,
                                                      @RequestBody StatusUpdateRequest req) {
        OrderDto updated = orderService.updateStatus(id, req.status(), req.reason());
        auditService.log(ud.getUsername(), roleOf(ud), "ORDER_STATUS_CHANGED", "ORDER",
                String.valueOf(id), "Status → " + req.status());
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/orders/{id}/approve-refund")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<OrderDto> approveRefund(@AuthenticationPrincipal UserDetails ud, @PathVariable UUID id) {
        OrderDto updated = orderService.approveRefund(id);
        auditService.log(ud.getUsername(), roleOf(ud), "REFUND_APPROVED", "ORDER", String.valueOf(id), null);
        return ResponseEntity.ok(updated);
    }

    public record RejectionRequest(String reason) {}

    @PatchMapping("/orders/{id}/reject-refund")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<OrderDto> rejectRefund(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable UUID id,
            @RequestBody RejectionRequest req) {
        OrderDto updated = orderService.rejectRefund(id, req.reason());
        auditService.log(ud.getUsername(), roleOf(ud), "REFUND_REJECTED", "ORDER", String.valueOf(id), null);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/orders/count-pending")
    public ResponseEntity<Long> getPendingOrderCount() {
        return ResponseEntity.ok(orderService.countPendingOrders());
    }

    @GetMapping("/orders/count-refunds")
    public ResponseEntity<Long> getRefundRequestCount() {
        return ResponseEntity.ok(orderService.countRefundRequests());
    }

    /* ============================================================
       BANNERS
       ============================================================ */

    @GetMapping("/banners")                                         // <-- RESTORED
    public ResponseEntity<List<BannerDto>> allBanners() {
        return ResponseEntity.ok(bannerService.getAll());
    }

    @PostMapping("/banners")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<BannerDto> createBanner(@AuthenticationPrincipal UserDetails ud,
                                                  @Valid @RequestBody BannerRequest req) {
        BannerDto created = bannerService.create(req);
        auditService.log(ud.getUsername(), roleOf(ud), "BANNER_CREATED", "BANNER",
                String.valueOf(created.id()), created.title());
        return ResponseEntity.ok(created);
    }

    @PutMapping("/banners/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<BannerDto> updateBanner(@AuthenticationPrincipal UserDetails ud,
                                                  @PathVariable UUID id,
                                                  @Valid @RequestBody BannerRequest req) {
        BannerDto updated = bannerService.update(id, req);
        auditService.log(ud.getUsername(), roleOf(ud), "BANNER_UPDATED", "BANNER",
                String.valueOf(id), updated.title());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/banners/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<Void> deleteBanner(@AuthenticationPrincipal UserDetails ud,
                                             @PathVariable UUID id) {
        bannerService.delete(id);
        auditService.log(ud.getUsername(), roleOf(ud), "BANNER_DELETED", "BANNER",
                String.valueOf(id), null);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/banners/{id}/move")
    public ResponseEntity<BannerDto> moveBanner(@AuthenticationPrincipal UserDetails ud,
                                                @PathVariable UUID id,
                                                @RequestParam int direction) {
        BannerDto updated = bannerService.move(id, direction);
        auditService.log(ud.getUsername(), roleOf(ud), "BANNER_MOVED", "BANNER",
                String.valueOf(id), "direction=" + direction);
        return ResponseEntity.ok(updated);
    }

    /* ============================================================
       CUSTOMERS
       ============================================================ */

    @GetMapping("/customers")                                       // <-- RESTORED
    public ResponseEntity<List<CustomerDto>> customers() {
        return ResponseEntity.ok(adminService.getCustomers());
    }

    @GetMapping("/requests")
    public ResponseEntity<List<RequestDto>> allRequests() {
        return ResponseEntity.ok(requestService.getAllRequests());
    }

    @PatchMapping("/requests/{id}/status")
    public ResponseEntity<RequestDto> updateRequestStatus(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable UUID id,
            @RequestBody UpdateRequestDto req) {
        RequestDto updated = requestService.updateStatus(id, req.status());
        auditService.log(ud.getUsername(), roleOf(ud), "REQUEST_UPDATED", "REQUEST", String.valueOf(id), "Status: " + req.status());
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/requests/{id}/reply")
    public ResponseEntity<Void> adminReply(@PathVariable UUID id, @RequestBody ReplyRequestDto req) {
        requestService.reply(id, "ADMIN", req.message());
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/requests/{id}/read")
    public ResponseEntity<Void> adminMarkRead(@PathVariable UUID id) {
        requestService.markAsRead(id, "ADMIN");
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/requests/{id}/close")
    public ResponseEntity<Void> closeRequest(@PathVariable UUID id) {
        requestService.closeRequest(id);
        return ResponseEntity.ok().build();
    }

    /* ============================================================
       FOOTER
       ============================================================ */

    @GetMapping("/site/footer")
    public ResponseEntity<SiteSettings> getFooter() {
        return ResponseEntity.ok(siteSettingsService.get());
    }

    @PutMapping("/site/footer")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<SiteSettings> updateFooter(@AuthenticationPrincipal UserDetails ud,
                                                     @RequestBody SiteSettings req) {
        SiteSettings updated = siteSettingsService.update(req);
        auditService.log(ud.getUsername(), roleOf(ud), "FOOTER_UPDATED", "SITE", "1", null);
        return ResponseEntity.ok(updated);
    }

    /* ============================================================
       COFFER
       ============================================================ */

    @GetMapping("/coffer")
    public ResponseEntity<List<CofferDtos.CofferDto>> allCoffer() {
        return ResponseEntity.ok(cofferService.getAll());
    }

    @PostMapping("/coffer")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<CofferDtos.CofferDto> createCoffer(@RequestBody CofferDtos.CofferRequest req) {
        return ResponseEntity.ok(cofferService.create(req));
    }

    @PutMapping("/coffer/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<CofferDtos.CofferDto> updateCoffer(@PathVariable UUID id, @RequestBody CofferDtos.CofferRequest req) {
        return ResponseEntity.ok(cofferService.update(id, req));
    }

    @DeleteMapping("/coffer/{id}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<Void> deleteCoffer(@PathVariable UUID id) {
        cofferService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /* ============================================================
       CUSTOMER REVIEWS
       ============================================================ */

    @GetMapping("/customers/{userId}/reviews")
    public ResponseEntity<List<ReviewDtos.AdminReviewDto>> getUserReviews(@PathVariable UUID userId) {
        return ResponseEntity.ok(reviewService.getReviewsByUser(userId));
    }

    @PatchMapping("/reviews/{reviewId}/reply")
    public ResponseEntity<Void> replyToReview(@PathVariable UUID reviewId, @RequestBody ReviewDtos.AdminReplyRequest req) {
        reviewService.replyToReview(reviewId, req.reply());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/reviews/{reviewId}/reply")
    public ResponseEntity<Void> deleteAdminReply(@PathVariable UUID reviewId) {
        reviewService.deleteAdminReply(reviewId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/reviews/{reviewId}")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<Void> deleteReview(@PathVariable UUID reviewId) {
        reviewService.deleteReviewByAdmin(reviewId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/reviews/count-unseen")
    public ResponseEntity<Long> getUnseenReviewCount() {
        return ResponseEntity.ok(reviewService.countUnseenReviews());
    }

    /* ---------------- helper ---------------- */

    private String roleOf(UserDetails ud) {
        return ud.getAuthorities().stream()
                .findFirst()
                .map(GrantedAuthority::getAuthority)
                .orElse("ROLE_SUBADMIN");
    }

    public record StatusUpdateRequest(String status, String reason) {}
}
