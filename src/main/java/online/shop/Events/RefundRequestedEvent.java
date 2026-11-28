package online.shop.Events;

import online.shop.Entity.Order;

public record RefundRequestedEvent(Order order) {}
