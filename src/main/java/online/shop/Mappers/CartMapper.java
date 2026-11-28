package online.shop.Mappers;

import online.shop.DTOs.CartDtos;
import online.shop.DTOs.ProductDtos;
import online.shop.Entity.Cart;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class CartMapper {
    public CartDtos.CartDto toDto(Cart cart) {
        List<CartDtos.CartItemDto> items = cart.getItems().stream().map(i -> {

            // Find the image URL for the selected variant
            String imgUrl = null;
            if (i.getVariantName() != null && !i.getVariantName().isBlank()) {
                imgUrl = i.getProduct().getVariants().stream()
                        .filter(v -> v.getName().equalsIgnoreCase(i.getVariantName()))
                        .map(online.shop.Entity.ProductVariant::getImageUrl)
                        .filter(url -> url != null && !url.isBlank())
                        .findFirst()
                        .orElse(null);
            }

            if (imgUrl == null) {
                imgUrl = i.getProduct().getImages().isEmpty() ? null : i.getProduct().getImages().get(0).getImageUrl();
            }

            return new CartDtos.CartItemDto(
                    i.getId(),
                    i.getProduct().getId(),
                    i.getProduct().getName(),
                    i.getProduct().getSlug(),
                    imgUrl,
                    i.getProduct().getFinalPrice(),
                    i.getQuantity(),
                    i.getSize(),
                    i.getLineTotal(),
                    i.getProduct().getStockQuantity(),
                    i.getVariantName(),
                    i.getProduct().getSizeType(),
                    // FIX: Convert Entity to DTO here
                    i.getProduct().getVariants().stream()
                            .map(v -> new ProductDtos.VariantDto(v.getId(), v.getName(), v.getImageUrl()))
                            .toList()
            );
        }).toList();

        BigDecimal subtotal = items.stream()
                .map(CartDtos.CartItemDto::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal savings = cart.getItems().stream()
                .map(i -> i.getProduct().getPrice()
                        .subtract(i.getProduct().getFinalPrice())
                        .multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int totalItems = items.stream().mapToInt(CartDtos.CartItemDto::quantity).sum();

        return new CartDtos.CartDto(cart.getId(), items, subtotal, savings, totalItems);
    }
}
