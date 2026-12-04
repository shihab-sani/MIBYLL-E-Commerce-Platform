package online.shop.Services;

import lombok.RequiredArgsConstructor;
import online.shop.DTOs.ProductDtos.*;
import online.shop.DTOs.RequestDtos.*;
import online.shop.Entity.CustomerRequest;
import online.shop.Entity.Product;
import online.shop.Entity.RequestMessage;
import online.shop.Entity.User;
import online.shop.Events.CloseInquiryEvent;
import online.shop.Events.InquiryRepliedEvent;
import online.shop.Events.NewInquiryEvent;
import online.shop.ExceptionsHandler.ApiException;
import online.shop.Mappers.RequestMapper;
import online.shop.Repositories.CustomerRequestRepository;
import online.shop.Repositories.ProductRepository;
import online.shop.Repositories.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RequestService {
    private final CustomerRequestRepository requestRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final RequestMapper requestMapper;

    @Transactional
    public void createRequest(String email, CreateRequestDto req) {
        if (req.productId() == null) throw ApiException.badRequest("Product is required");
        if (req.message() == null || req.message().isBlank()) throw ApiException.badRequest("Message is required");

        User user = userRepository.findByEmail(email).orElseThrow(() -> ApiException.notFound("User not found"));
        Product product = productRepository.findById(req.productId())
                .orElseThrow(() -> ApiException.notFound("Product not found"));

        CustomerRequest request = CustomerRequest.builder()
                .user(user).product(product)
                .size(req.size()).variantName(req.variantName())
                .build();

        RequestMessage firstMsg = RequestMessage.builder()
                .request(request).senderRole("CUSTOMER").message(req.message()).build();
        request.getMessages().add(firstMsg);
        eventPublisher.publishEvent(new NewInquiryEvent(request));

        requestRepository.save(request);
    }

    /* ---- customer-facing operations: always verify the request belongs to the caller ---- */

    @Transactional
    public void customerReply(String email, UUID requestId, String text) {
        requireOwned(email, requestId);
        reply(requestId, "CUSTOMER", text);
    }

    @Transactional
    public void customerMarkAsRead(String email, UUID requestId) {
        requireOwned(email, requestId);
        markAsRead(requestId, "CUSTOMER");
    }

    @Transactional
    public void customerCloseRequest(String email, UUID requestId) {
        requireOwned(email, requestId);
        closeRequest(requestId);
    }

    private void requireOwned(String email, UUID requestId) {
        CustomerRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("Request not found"));
        if (!req.getUser().getEmail().equalsIgnoreCase(email)) {
            // 404 rather than 403 so request IDs belonging to other users can't be probed
            throw ApiException.notFound("Request not found");
        }
    }

    @Transactional
    public void reply(UUID requestId, String role, String text) {
        if (text == null || text.isBlank()) throw ApiException.badRequest("Message is required");

        CustomerRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("Request not found"));

        // ADD THIS CHECK:
        if ("CLOSED".equals(req.getStatus())) {
            throw ApiException.badRequest("This conversation is closed.");
        }

        RequestMessage msg = RequestMessage.builder()
                .request(req).senderRole(role).message(text).build();

        if ("ADMIN".equals(role)) {
            msg.setReadByAdmin(true);
            req.setStatus("REPLIED");
        } else {
            msg.setReadByCustomer(true);
            req.setStatus("PENDING");
        }

        req.getMessages().add(msg);
        requestRepository.save(req);
        eventPublisher.publishEvent(new InquiryRepliedEvent(req));
    }

    @Transactional
    public void markAsRead(UUID requestId, String role) {
        CustomerRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("Request not found"));
        for (RequestMessage msg : req.getMessages()) {
            if ("CUSTOMER".equals(role) && "ADMIN".equals(msg.getSenderRole())) msg.setReadByCustomer(true);
            if ("ADMIN".equals(role) && "CUSTOMER".equals(msg.getSenderRole())) msg.setReadByAdmin(true);
        }
        requestRepository.save(req);
    }

    @Transactional
    public void markAllAsRead(String email, String role) {
        User user = userRepository.findByEmail(email).orElseThrow();
        List<CustomerRequest> requests = requestRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        for (CustomerRequest req : requests) {
            for (RequestMessage msg : req.getMessages()) {
                if ("CUSTOMER".equals(role) && "ADMIN".equals(msg.getSenderRole())) msg.setReadByCustomer(true);
                if ("ADMIN".equals(role) && "CUSTOMER".equals(msg.getSenderRole())) msg.setReadByAdmin(true);
            }
            requestRepository.save(req);
        }
    }

    @Transactional(readOnly = true)
    public List<RequestDto> getMyRequests(String email) {
        User user = userRepository.findByEmail(email).orElseThrow(() -> ApiException.notFound("User not found"));
        return requestRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream().map(requestMapper::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<RequestDto> getAllRequests() {
        return requestRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(requestMapper::toDto).toList();
    }

    @Transactional
    public RequestDto updateStatus(UUID id, String status) {
        CustomerRequest req = requestRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Request not found"));

        String upper = status.toUpperCase();
        if (!upper.equals("PENDING") && !upper.equals("REPLIED") && !upper.equals("CLOSED")) {
            throw ApiException.badRequest("Invalid request status.");
        }

        req.setStatus(upper);
        return requestMapper.toDto(requestRepository.save(req));
    }

    @Transactional
    public void closeRequest(UUID id) {
        CustomerRequest req = requestRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Request not found"));
        req.setStatus("CLOSED");
        requestRepository.save(req);
        eventPublisher.publishEvent(new CloseInquiryEvent(req));
    }
}
