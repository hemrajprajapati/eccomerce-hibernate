package com.ecommerce.services.serviceInterfaces;

import com.ecommerce.dto.order.CartRequestDto;
import com.ecommerce.dto.order.CartResponseDto;
import com.ecommerce.dto.order.CheckoutRequestDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.models.order.CartOwner;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.services.CartException;
import com.ecommerce.services.ValidationException;

/**
 * Cart and checkout logic. Every write runs in its own transaction and is rolled back on any exception.
 * Works for logged-in users and anonymous visitors alike (see {@link CartOwner}).
 */
public interface CartServiceInterface {

    /** Carries out the requested action (add, update or remove). An unknown action changes nothing. */
    void apply(CartOwner owner, CartRequestDto _cartRequestDto) throws CartException;

    /** The cart priced at current product prices. Empty if there is no cart; owner may be null (no cart yet). */
    CartResponseDto getCart(CartOwner owner);

    /** Total units in the cart (for the header badge). */
    int countItems(CartOwner owner);

    /**
     * On login: moves the anonymous visitor's cart into the user's cart (quantities added,
     * capped at stock and the per-line maximum), then deletes the guest cart.
     */
    void mergeGuestCart(String guestToken, long userId) throws CartException;

    /** Why this cart can't be checked out, or null if it can. */
    String findCheckoutProblem(CartResponseDto _cartResponseDto);

    /** The payment method to preselect: Cash on Delivery, unless only online payment is possible. */
    PaymentMethod defaultPaymentMethod(CartResponseDto _cartResponseDto);

    /**
     * Checks the delivery address, the OTP-verified mobile number and the payment method, then places the order.
     * Throws ValidationException with one message per wrong field. A Cash on Delivery order is confirmed by email.
     *
     * @param baseUrl the site's address, for links in the emails
     */
    OrderResponseDto placeOrder(long userId, CheckoutRequestDto _checkoutRequestDto, String baseUrl)
            throws ValidationException, CartException;
}
