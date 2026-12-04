package online.shop.Services;

import lombok.RequiredArgsConstructor;
import online.shop.DTOs.ReviewDtos.*;
import online.shop.Entity.*;
import online.shop.Events.NewReviewEvent;
import online.shop.Events.ReviewRepliedEvent;
import online.shop.ExceptionsHandler.ApiException;
import online.shop.Repositories.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReviewService {
    private final ProductReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository; // ✅ Added for purchase check
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<ReviewDto> getReviews(UUID productId) {
        return reviewRepository.findByProductIdOrderByCreatedAtDesc(productId)
                .stream().map(r -> new ReviewDto(
                        r.getId(),
                        // ✅ FIX: Only show first name and initial for privacy
                        maskName(r.getUser().getFullName()),
                        r.getRating(),
                        r.getComment(), r.getImageUrls(), r.getAdminReply(), r.getCreatedAt()
                )).toList();
    }

    @Transactional
    public void addReview(String email, UUID productId, ReviewRequest req) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> ApiException.notFound("User not found"));
        Product product = productRepository.findById(productId).orElseThrow(() -> ApiException.notFound("Product not found"));

        if (req.rating() < 1 || req.rating() > 5) throw ApiException.badRequest("Rating must be between 1 and 5");
        if (req.comment() != null && req.comment().length() > 2000) throw ApiException.badRequest("Comment too long");

        // ✅ FIX: Purchase Check (Requires adding 'existsByUserIdAndItemsProductId...' to OrderRepository)
        boolean hasPurchased = orderRepository.existsByUserIdAndItems_Product_IdAndStatus(user.getId(), productId, OrderStatus.DELIVERED);
        if (!hasPurchased) {
            throw ApiException.badRequest("You can only review products you have purchased and received.");
        }

        // ✅ FIX: Validate Image URLs (prevent javascript:)
        validateUrls(req.imageUrls());

        ProductReview review = ProductReview.builder()
                .product(product).user(user).rating(req.rating())
                .comment(req.comment())
                .imageUrls(req.imageUrls() != null ? req.imageUrls() : new java.util.ArrayList<>())
                .build();

        reviewRepository.save(review);
        eventPublisher.publishEvent(new NewReviewEvent(review));
    }

    @Transactional
    public void updateReview(String email, UUID reviewId, ReviewRequest req) {
        ProductReview review = reviewRepository.findById(reviewId).orElseThrow(() -> ApiException.notFound("Review not found"));
        if (!review.getUser().getEmail().equalsIgnoreCase(email)) throw ApiException.badRequest("Unauthorized");

        if (req.rating() < 1 || req.rating() > 5) throw ApiException.badRequest("Rating must be between 1 and 5");
        if (req.comment() != null && req.comment().length() > 2000) throw ApiException.badRequest("Comment too long");

        validateUrls(req.imageUrls());

        review.setRating(req.rating());
        review.setComment(req.comment());
        review.setImageUrls(req.imageUrls() != null ? req.imageUrls() : new java.util.ArrayList<>());
        reviewRepository.save(review);
    }

    // ✅ Helper for URL validation
    private void validateUrls(List<String> urls) {
        if (urls == null) return;
        for (String url : urls) {
            if (url.startsWith("/")) continue;

            try {
                URI uri = new URI(url);
                String scheme = uri.getScheme();
                if (scheme == null || (!scheme.equals("http") && !scheme.equals("https"))) {
                    throw ApiException.badRequest("Invalid image URL");
                }
            } catch (Exception e) {
                throw ApiException.badRequest("Malformed image URL");
            }
        }
    }

    private String maskName(String name) {
        if (name == null || name.isBlank()) return "Anonymous";
        // ✅ FIX: Split by any whitespace, ignoring empty strings
        String[] parts = name.trim().split("\\s+");
        if (parts.length > 1) {
            return parts[0] + " " + parts[1].charAt(0) + ".";
        }
        return parts[0];
    }

    @Transactional
    public void deleteReview(String email, UUID reviewId) {
        ProductReview review = reviewRepository.findById(reviewId).orElseThrow(() -> ApiException.notFound("Review not found"));
        if (!review.getUser().getEmail().equalsIgnoreCase(email)) throw ApiException.badRequest("Unauthorized");
        reviewRepository.delete(review);
    }

    @Transactional(readOnly = false)
    public List<AdminReviewDto> getReviewsByUser(UUID userId) {
        List<ProductReview> reviews = reviewRepository.findByUserIdOrderByCreatedAtDesc(userId);
        boolean updated = false;
        for (ProductReview r : reviews) {
            if (!r.isSeenByAdmin()) { r.setSeenByAdmin(true); updated = true; }
        }
        if (updated) reviewRepository.saveAll(reviews);

        return reviews.stream().map(r -> new AdminReviewDto(
                r.getId(), r.getProduct().getId(), r.getProduct().getName(), r.getProduct().getSlug(),
                r.getProduct().getImages().isEmpty() ? null : r.getProduct().getImages().get(0).getImageUrl(),
                r.getRating(), r.getComment(), r.getImageUrls(), r.getAdminReply(), r.getCreatedAt()
        )).toList();
    }

    @Transactional
    public void replyToReview(UUID reviewId, String reply) {
        ProductReview review = reviewRepository.findById(reviewId).orElseThrow(() -> ApiException.notFound("Review not found"));
        review.setAdminReply(reply);
        review.setSeenByCustomer(false);
        reviewRepository.save(review);
        eventPublisher.publishEvent(new ReviewRepliedEvent(review));
    }

    @Transactional
    public void deleteAdminReply(UUID reviewId) {
        ProductReview review = reviewRepository.findById(reviewId).orElseThrow(() -> ApiException.notFound("Review not found"));
        review.setAdminReply(null);
        reviewRepository.save(review);
    }

    @Transactional
    public void deleteReviewByAdmin(UUID reviewId) {
        if (!reviewRepository.existsById(reviewId)) throw ApiException.notFound("Review not found");
        reviewRepository.deleteById(reviewId);
    }

    @Transactional(readOnly = true)
    public long countUnseenReviews() { return reviewRepository.countBySeenByAdminFalse(); }

    @Transactional(readOnly = true)
    public List<CustomerReviewDto> getMyReviews(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return reviewRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream().map(r -> new CustomerReviewDto(
                r.getId(), r.getProduct().getId(), r.getProduct().getName(), r.getProduct().getSlug(),
                r.getProduct().getImages().isEmpty() ? null : r.getProduct().getImages().get(0).getImageUrl(),
                r.getRating(), r.getComment(), r.getImageUrls(), r.getAdminReply(), r.getCreatedAt()
        )).toList();
    }

    @Transactional(readOnly = true)
    public long countUnreadReplies(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return reviewRepository.countByUserIdAndAdminReplyIsNotNullAndSeenByCustomerFalse(user.getId());
    }

    @Transactional
    public void markRepliesAsSeen(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        List<ProductReview> reviews = reviewRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        boolean updated = false;
        for (ProductReview r : reviews) {
            if (!r.isSeenByCustomer() && r.getAdminReply() != null) { r.setSeenByCustomer(true); updated = true; }
        }
        if (updated) reviewRepository.saveAll(reviews);
    }
}
