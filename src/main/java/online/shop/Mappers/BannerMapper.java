package online.shop.Mappers;

import lombok.RequiredArgsConstructor;
import online.shop.DTOs.BannerDtos;
import online.shop.Entity.Banner;
import online.shop.Entity.Product;
import online.shop.Repositories.ProductRepository;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BannerMapper {
    private final ProductRepository productRepository;

    public BannerDtos.BannerDto toDto(Banner b) {
        String slug = null;
        if (b.getLinkedProductId() != null) {
            slug = productRepository.findById(b.getLinkedProductId())
                    .map(Product::getSlug).orElse(null);
        }

        java.util.List<BannerDtos.BannerMediaDto> mediaDtos = b.getMediaList().stream()
                .map(m -> new BannerDtos.BannerMediaDto(m.getId(), m.getMediaUrl(), m.getMediaType(), m.getDisplayOrder()))
                .toList();

        return new BannerDtos.BannerDto(
                b.getId(), b.getTitle(), b.getSubtitle(), b.getCtaText(), b.getCtaLink(),
                b.getPosition() == null ? "TOP" : b.getPosition(), b.getLinkedProductId(), slug,
                b.getDisplayOrder(), b.isActive(), b.getCreatedAt(), mediaDtos
        );
    }
}
