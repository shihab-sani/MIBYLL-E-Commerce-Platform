package online.shop.DTOs;

import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class ReviewDtos {
    // ✅ FIX: Removed userEmail
    public record ReviewDto(
            UUID id, String userName, Integer rating, String comment,
            List<String> imageUrls, String adminReply, LocalDateTime createdAt
    ) {}

    public record ReviewRequest(
            Integer rating, @Size(max = 2000) String comment, List<String> imageUrls
    ) {}

    public record AdminReviewDto(
            UUID id, UUID productId, String productName, String productSlug, String productImage,
            Integer rating, String comment, List<String> imageUrls, String adminReply, LocalDateTime createdAt
    ) {}

    public record CustomerReviewDto(
            UUID id, UUID productId, String productName, String productSlug, String productImage,
            Integer rating, String comment, List<String> imageUrls, String adminReply, LocalDateTime createdAt
    ) {}

    public record AdminReplyRequest(String reply) {}
}
