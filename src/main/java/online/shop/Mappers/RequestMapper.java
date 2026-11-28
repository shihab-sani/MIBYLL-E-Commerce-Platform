package online.shop.Mappers;

import online.shop.DTOs.RequestDtos;
import online.shop.Entity.CustomerRequest;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RequestMapper {
    public RequestDtos.RequestDto toDto(CustomerRequest r) {
        String img = r.getProduct().getImages().isEmpty() ? null : r.getProduct().getImages().get(0).getImageUrl();

        List<RequestDtos.MessageDto> msgs = r.getMessages().stream()
                .map(m -> new RequestDtos.MessageDto(m.getId(), m.getSenderRole(), m.getMessage(), m.getCreatedAt()))
                .toList();

        boolean unreadC = r.getMessages().stream().anyMatch(m -> !m.isReadByCustomer() && "ADMIN".equals(m.getSenderRole()));
        boolean unreadA = r.getMessages().stream().anyMatch(m -> !m.isReadByAdmin() && "CUSTOMER".equals(m.getSenderRole()));

        return new RequestDtos.RequestDto(r.getId(), r.getUser().getFullName(), r.getUser().getEmail(),
                r.getProduct().getId(), r.getProduct().getName(), img,
                r.getSize(), r.getVariantName(), r.getStatus(), msgs, unreadC, unreadA, r.getCreatedAt());
    }
}
