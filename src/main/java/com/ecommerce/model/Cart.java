package com.ecommerce.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A shopping cart. Belongs either to a logged-in user (user set) or to an anonymous visitor
 * (guestToken set, matching the visitor's "cart_token" cookie). Exactly one of the two is set.
 */
@Entity
@Table(name = "carts")
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Column(name = "guest_token", unique = true, length = 64)
    private String guestToken;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<CartItem> items = new ArrayList<>();

    public Cart() {
    }

    public static Cart forUser(User user) {
        Cart c = new Cart();
        c.user = user;
        c.touch();
        return c;
    }

    public static Cart forGuest(String token) {
        Cart c = new Cart();
        c.guestToken = token;
        c.touch();
        return c;
    }

    public void touch() {
        updatedAt = LocalDateTime.now();
    }

    public CartItem findItem(long productId) {
        return items.stream().filter(i -> i.getProduct().getId() == productId).findFirst().orElse(null);
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getGuestToken() { return guestToken; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public List<CartItem> getItems() { return items; }
}
