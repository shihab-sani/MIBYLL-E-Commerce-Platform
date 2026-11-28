package online.shop.Events;

import online.shop.Entity.CustomerRequest;

public record NewInquiryEvent(CustomerRequest request) {}
