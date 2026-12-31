package com.ecommerce.services.serviceInterfaces;

import java.time.LocalDateTime;

import com.ecommerce.dto.common.DashboardResponseDto;
import com.ecommerce.models.payment.PaymentMethod;

/** The admin dashboard. */
public interface DashboardServiceInterface {

    /**
     * Totals and the newest orders between from (inclusive) and to (exclusive), plus user and product counts.
     *
     * @param method only orders with this payment method; null means any
     */
    DashboardResponseDto getDashboard(LocalDateTime from, LocalDateTime to, PaymentMethod method);
}
