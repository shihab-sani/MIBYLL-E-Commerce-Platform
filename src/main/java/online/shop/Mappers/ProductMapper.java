package online.shop.Mappers;

import online.shop.DTOs.ProductDtos;
import online.shop.Entity.Product;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class ProductMapper {
    public ProductDtos.ProductDto toDto(Product p) {
        List<String> images = new ArrayList<>();
        if (p.getImages() != null) {
            p.getImages().forEach(img -> images.add(img.getImageUrl()));
        }
        List<ProductDtos.VariantDto> variants = p.getVariants().stream()
                .map(v -> new ProductDtos.VariantDto(v.getId(), v.getName(), v.getImageUrl())).toList();
        return new ProductDtos.ProductDto(
                p.getId(), p.getName(), p.getSlug(), p.getDescription(),
                p.getPrice(), p.getDiscountPercent(), p.getFinalPrice(),
                p.getStockQuantity(), p.getBrand(), p.isActive(),
                p.getCategory() != null ? p.getCategory().getId() : null,
                p.getCategory() != null ? p.getCategory().getName() : null,
                images, p.getCreatedAt(), p.getSizeType(), variants, p.isFeatured(),
                p.getDisabledSizes()
        );
    }
}
