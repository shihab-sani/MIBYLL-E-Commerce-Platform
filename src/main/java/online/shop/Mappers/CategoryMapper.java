package online.shop.Mappers;

import online.shop.DTOs.CategoryDtos;
import online.shop.Entity.Categories;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CategoryMapper {
    public CategoryDtos.CategoryDto toDto(Categories c) {
        List<CategoryDtos.CategoryDto> subs = c.getSubcategories() != null
                ? c.getSubcategories().stream().map(this::toDto).toList()
                : List.of();

        return new CategoryDtos.CategoryDto(
                c.getId(), c.getName(), c.getSlug(),
                c.getDescription(), c.getImageUrl(),
                c.getParent() != null ? c.getParent().getId() : null,
                subs
        );
    }
}
