package com.ecommerce.dto.order;

/**
 * A change to the cart. Prices are never accepted from the client.
 *
 * @param action   add, update or remove
 * @param quantity for add; 1 if missing
 * @param op       for update: dec takes one away, anything else adds one
 * @param returnTo for add: "products" goes back to the product list instead of the cart
 */
public record CartRequestDto(String action, Long productId, Integer quantity, String op, String returnTo) {

    public CartRequestDto {
        if (quantity == null) {
            quantity = 1;
        }
    }

    public boolean isAdd() {
        return "add".equals(action);
    }
}
