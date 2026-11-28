package online.shop.Events;

import online.shop.Entity.Order;

public record OrderStatusChangedEvent(Order order) {}
