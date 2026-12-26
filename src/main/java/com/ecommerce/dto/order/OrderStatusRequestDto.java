package com.ecommerce.dto.order;

import com.ecommerce.models.order.OrderStatus;

/** Back office: changes an order's status. returnQuery restores the report's filters afterwards. */
public record OrderStatusRequestDto(Long orderId, OrderStatus newStatus, String returnQuery) {
}
