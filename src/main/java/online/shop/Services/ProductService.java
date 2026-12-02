package online.shop.Services;

import lombok.RequiredArgsConstructor;
import online.shop.DTOs.ProductDtos.*;
import online.shop.Entity.*;
import online.shop.ExceptionsHandler.ApiException;
import online.shop.Mappers.ProductMapper;
import online.shop.Repositories.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductService {
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final FileStorageService fileStorageService;
    private final CartItemRepository cartItemRepository;
    private final OrderItemRepository orderItemRepository;
    private final CustomerRequestRepository customerRequestRepository;
    private final ProductMapper productMapper;
    private final ProductReviewRepository reviewRepository;
    private final WishListRepository wishlistRepository;

    /* ------------ PUBLIC READ ------------ */

    @Transactional(readOnly = true)
    public Page<ProductDto> search(String categorySlug, String q, Boolean featured, int page, int size, String sort) {
        Sort sorting = switch (sort == null ? "" : sort) {
            case "price_asc"  -> Sort.by(Sort.Direction.ASC, "price");
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "price");
            case "name_asc"   -> Sort.by(Sort.Direction.ASC, "name");
            default           -> Sort.by(Sort.Direction.DESC, "createdAt");
        };

        Pageable pageable = PageRequest.of(page, size, sorting);
        String cat = (categorySlug == null || categorySlug.isBlank()) ? null : categorySlug;
        String query = (q == null || q.isBlank()) ? null : q.trim();

        return productRepository.search(cat, query, featured, pageable).map(productMapper::toDto);
    }

    @Transactional(readOnly = true)
    public ProductDto getBySlug(String slug) {
        Product p = productRepository.findBySlug(slug)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        if (!p.isActive()) throw ApiException.notFound("Product not available");
        return productMapper.toDto(p);
    }

    /* ------------ ADMIN CRUD ------------ */

    @Transactional(readOnly = true)
    public List<ProductDto> adminListAll() {
        return productRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream().map(productMapper::toDto).toList();
    }

    @Transactional
    public ProductDto create(ProductRequest req) {
        String baseSlug = (req.slug() != null && !req.slug().isBlank())
                ? CategoryService.slugify(req.slug())
                : CategoryService.slugify(req.name());

        String slug = baseSlug;
        int i = 1;
        while (productRepository.existsBySlug(slug)) {
            slug = baseSlug + "-" + i++;
        }

        Product p = Product.builder()
                .name(req.name())
                .slug(slug)
                .description(req.description())
                .price(req.price())
                .discountPercent(req.discountPercent() == null ? 0 : req.discountPercent())
                .stockQuantity(req.stockQuantity())
                .brand(req.brand())
                .active(req.active() == null || req.active())
                .featured(req.featured())
                .build();

        if (req.disabledSizes() != null) {
            p.getDisabledSizes().addAll(req.disabledSizes());
        }


        p.setSizeType(req.sizeType() == null ? "CLOTHING" : req.sizeType());
        if (req.variants() != null) {
            p.getVariants().clear();
            for (VariantRequest v : req.variants()) {
                p.getVariants().add(ProductVariant.builder().product(p).name(v.name()).imageUrl(v.imageUrl()).build());
            }
        }

        if (req.categoryId() != null) {
            Categories c = categoryRepository.findById(req.categoryId())
                    .orElseThrow(() -> ApiException.notFound("Category not found"));
            p.setCategory(c);
        }

        attachImages(p, req.images());
        return productMapper.toDto(productRepository.save(p));
    }

    @Transactional
    public ProductDto update(UUID id, ProductRequest req) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Product not found"));

        // 1. Capture old main images
        List<String> oldImages = p.getImages().stream()
                .map(ProductImage::getImageUrl)
                .toList();

        // 2. Capture old variant images
        List<String> oldVariantImages = p.getVariants().stream()
                .map(ProductVariant::getImageUrl)
                .filter(url -> url != null && !url.isBlank())
                .toList();

        p.setName(req.name());
        if (req.slug() != null && !req.slug().isBlank()) p.setSlug(CategoryService.slugify(req.slug()));
        p.setDescription(req.description());
        p.setPrice(req.price());
        p.setDiscountPercent(req.discountPercent() == null ? 0 : req.discountPercent());
        p.setStockQuantity(req.stockQuantity());
        p.setBrand(req.brand());
        p.setFeatured(req.featured());
        if (req.active() != null) p.setActive(req.active());

        p.getDisabledSizes().clear();
        if (req.disabledSizes() != null) {
            p.getDisabledSizes().addAll(req.disabledSizes());
        }

        p.setSizeType(req.sizeType() == null ? "CLOTHING" : req.sizeType());
        if (req.variants() != null) {
            p.getVariants().clear();
            for (VariantRequest v : req.variants()) {
                p.getVariants().add(ProductVariant.builder().product(p).name(v.name()).imageUrl(v.imageUrl()).build());
            }
        }

        if (req.categoryId() != null) {
            Categories c = categoryRepository.findById(req.categoryId())
                    .orElseThrow(() -> ApiException.notFound("Category not found"));
            p.setCategory(c);
        } else {
            p.setCategory(null);
        }

        p.getImages().clear();
        attachImages(p, req.images());
        Product saved = productRepository.save(p);

        // 3. Determine which main images were removed during the update
        List<String> newImages = req.images() != null ? req.images() : List.of();
        List<String> imagesToDelete = new ArrayList<>(oldImages.stream()
                .filter(img -> !newImages.contains(img))
                .toList());

        // 4. Determine which variant images were removed during the update
        List<String> newVariantImages = req.variants() != null
                ? req.variants().stream().map(VariantRequest::imageUrl).filter(Objects::nonNull).toList()
                : List.of();

        List<String> variantImagesToDelete = oldVariantImages.stream()
                .filter(img -> !newVariantImages.contains(img))
                .toList();

        // 5. Combine and delete files
        imagesToDelete.addAll(variantImagesToDelete);
        registerFileDeletionAfterCommit(imagesToDelete);

        return productMapper.toDto(saved);
    }

    @Transactional
    public void delete(UUID id) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Product not found"));

        // --- NEW: Check for open inquiries ---
        List<CustomerRequest> requests = customerRequestRepository.findByProductId(id);
        boolean hasOpenInquiries = requests.stream()
                .anyMatch(req -> !"CLOSED".equals(req.getStatus()));

        if (hasOpenInquiries) {
            throw ApiException.badRequest("Cannot delete product. Please close all ongoing customer inquiries first.");
        }

        // If all are closed, delete them along with the product
        if (!requests.isEmpty()) {
            customerRequestRepository.deleteAll(requests);
        }
        // -------------------------------------

        reviewRepository.deleteByProductId(id);
        wishlistRepository.deleteByProductId(id);

        cartItemRepository.deleteByProductId(id);
        orderItemRepository.nullifyProductReference(id);

        List<String> imageUrls = new ArrayList<>(p.getImages().stream()
                .map(ProductImage::getImageUrl)
                .toList());

        p.getVariants().stream()
                .map(ProductVariant::getImageUrl)
                .filter(url -> url != null && !url.isBlank())
                .forEach(imageUrls::add);

        productRepository.delete(p);
        registerFileDeletionAfterCommit(imageUrls);
    }

    private void registerFileDeletionAfterCommit(List<String> fileUrls) {
        if (fileUrls == null || fileUrls.isEmpty()) return;

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    fileStorageService.deleteFiles(fileUrls);
                }
            });
        } else {
            fileStorageService.deleteFiles(fileUrls);
        }
    }

    @Transactional
    public ProductDto updatePrice(UUID id, BigDecimal price) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        p.setPrice(price);
        return productMapper.toDto(productRepository.save(p));
    }

    @Transactional
    public ProductDto updateDiscount(UUID id, Integer discountPercent) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        p.setDiscountPercent(discountPercent);
        return productMapper.toDto(productRepository.save(p));
    }

    @Transactional
    public ProductDto updateStock(UUID id, Integer stock) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        p.setStockQuantity(stock);
        return productMapper.toDto(productRepository.save(p));
    }

    @Transactional(readOnly = true)
    public List<ProductDto> getRelated(UUID productId, UUID categoryId) {
        if (categoryId == null) return List.of();
        return productRepository.findTop8ByCategoryIdAndIdNotAndActiveTrue(categoryId, productId)
                .stream().map(productMapper::toDto).toList();
    }

    /* ------------ helpers ------------ */

    private void attachImages(Product p, List<String> urls) {
        if (urls == null) return;
        int order = 0;
        for (String url : urls) {
            if (url == null || url.isBlank()) continue;
            p.getImages().add(ProductImage.builder()
                    .imageUrl(url.trim())
                    .displayOrder(order++)
                    .product(p)
                    .build());
        }
    }
}
