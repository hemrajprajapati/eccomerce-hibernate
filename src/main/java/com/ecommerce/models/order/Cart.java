package com.ecommerce.models.order;

import com.ecommerce.models.common.BaseEntity;
import com.ecommerce.models.auth.User;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;

/**
 * A shopping cart. Belongs either to a logged-in user (user set) or to an anonymous visitor
 * (guestToken set, matching the visitor's "cart_token" cookie). Exactly one of the two is set.
 */
@Entity
@Table(name = "carts")
public class Cart extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Column(name = "guest_token", unique = true, length = 64)
    private String guestToken;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<CartItem> items = new ArrayList<>();

    public Cart() {
    }

    public static Cart forUser(User _user) {
        Cart _cart = new Cart();
        _cart.user = _user;
        return _cart;
    }

    public static Cart forGuest(String token) {
        Cart _cart = new Cart();
        _cart.guestToken = token;
        return _cart;
    }

    /** Marks the cart itself as changed when only its items were (their rows are in cart_items). */
    public void touch() {
        stampUpdated();
    }

    public CartItem findItem(long productId) {
        return items.stream().filter(_cartItem -> _cartItem.getProduct().getId() == productId).findFirst().orElse(null);
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getGuestToken() { return guestToken; }
    public List<CartItem> getItems() { return items; }
}
