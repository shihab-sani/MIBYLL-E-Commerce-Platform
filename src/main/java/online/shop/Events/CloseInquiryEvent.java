package online.shop.Events;

import online.shop.Entity.CustomerRequest;

public record CloseInquiryEvent(CustomerRequest request) {}
