package online.shop.Mappers;

import online.shop.DTOs.CofferDtos;
import online.shop.Entity.Coffer;
import org.springframework.stereotype.Component;

@Component
public class CofferMapper {
    public CofferDtos.CofferDto toDto(Coffer c) {
        return new CofferDtos.CofferDto(c.getId(), c.getYear(), c.getTitle(), c.getDescription(), c.getImageUrl(), c.getDisplayOrder());
    }
}
