package com.ecommerce.service;

import com.ecommerce.model.Cart;
import com.ecommerce.model.CartItem;
import com.ecommerce.model.CustomerOrder;
import com.ecommerce.model.DeliveryAddress;
import com.ecommerce.model.PaymentMethod;
import com.ecommerce.model.PaymentStatus;
import com.ecommerce.model.Product;
import com.ecommerce.model.User;
import com.ecommerce.util.HibernateUtil;
import com.ecommerce.util.PricingConfig;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.ArrayList;
import java.util.List;

/**
 * Cart and checkout logic. Every write runs in its own Hibernate transaction and is rolled back on any exception.
 * Works for logged-in users and anonymous visitors alike (see {@link CartOwner}).
 */
public class CartService {

    /** Runs work inside a transaction; rolls back on any exception. */
    private interface TxWork<T> {
        T run(Session s) throws CartException;
    }

    private <T> T inTransaction(TxWork<T> work) throws CartException {
        Session s = HibernateUtil.getSessionFactory().openSession();
        Transaction tx = null;
        try {
            tx = s.beginTransaction();
            T result = work.run(s);
            tx.commit();
            return result;
        } catch (CartException | RuntimeException e) {
            if (tx != null && tx.isActive()) tx.rollback(); // session still open here
            throw e;
        } finally {
            s.close();
        }
    }

    // ---------------- cart operations ----------------

    /** Adds quantity of a product; increments the line if the product is already in the cart. */
    public void addItem(CartOwner owner, long productId, int quantity) throws CartException {
        int qty = Math.max(1, Math.min(quantity, PricingConfig.MAX_QTY_PER_ITEM));
        inTransaction(s -> {
            Product product = s.get(Product.class, productId);
            if (product == null) throw new CartException("That product is no longer available.");
            Cart cart = findOrCreateCart(s, owner);
            CartItem item = cart.findItem(productId);
            int newQty = (item == null ? 0 : item.getQuantity()) + qty;
            checkStock(product, newQty, item == null ? 0 : item.getQuantity());
            if (item == null) {
                cart.getItems().add(new CartItem(cart, product, newQty));
            } else {
                item.setQuantity(newQty);
            }
            cart.touch();
            return null;
        });
    }

    /** Changes a line by delta (+1 / -1). Reaching 0 removes the line. */
    public void changeQuantity(CartOwner owner, long productId, int delta) throws CartException {
        inTransaction(s -> {
            Cart cart = findCart(s, owner);
            CartItem item = cart == null ? null : cart.findItem(productId);
            if (item == null) return null;
            int newQty = item.getQuantity() + delta;
            if (newQty <= 0) {
                cart.getItems().remove(item); // orphanRemoval deletes the row
            } else {
                if (delta > 0) checkStock(item.getProduct(), newQty, item.getQuantity());
                item.setQuantity(newQty);
            }
            cart.touch();
            return null;
        });
    }

    public void removeItem(CartOwner owner, long productId) throws CartException {
        inTransaction(s -> {
            Cart cart = findCart(s, owner);
            CartItem item = cart == null ? null : cart.findItem(productId);
            if (item != null) {
                cart.getItems().remove(item);
                cart.touch();
            }
            return null;
        });
    }

    /** Cart Summary priced at current product prices. Empty summary if there is no cart. */
    public CartSummary getSummary(CartOwner owner) {
        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            Cart cart = findCart(s, owner);
            List<CartSummary.Line> lines = new ArrayList<>();
            if (cart != null) {
                for (CartItem i : cart.getItems()) {
                    Product p = i.getProduct();
                    lines.add(new CartSummary.Line(p.getId(), p.getName(), p.getImageUrl(), p.getPrice(),
                            i.getQuantity(), p.getStockQuantity()));
                }
            }
            return CartSummary.of(lines);
        }
    }

    /** Total units in the cart (for the header badge). */
    public int countItems(CartOwner owner) {
        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            String where = owner.isGuest() ? "i.cart.guestToken = :o" : "i.cart.user.id = :o";
            Long n = s.createQuery("SELECT coalesce(sum(i.quantity), 0) FROM CartItem i WHERE " + where, Long.class)
                    .setParameter("o", owner.isGuest() ? owner.guestToken() : owner.userId())
                    .getSingleResult();
            return n == null ? 0 : n.intValue();
        }
    }

    /**
     * On login: moves the anonymous visitor's cart into the user's cart (quantities added,
     * capped at stock and the per-line maximum), then deletes the guest cart.
     */
    public void mergeGuestCart(String guestToken, long userId) throws CartException {
        inTransaction(s -> {
            Cart guest = findCart(s, CartOwner.guest(guestToken));
            if (guest == null) return null;
            if (!guest.getItems().isEmpty()) {
                Cart mine = findOrCreateCart(s, CartOwner.user(userId));
                for (CartItem gi : guest.getItems()) {
                    Product p = gi.getProduct();
                    CartItem existing = mine.findItem(p.getId());
                    int wanted = (existing == null ? 0 : existing.getQuantity()) + gi.getQuantity();
                    int qty = Math.min(wanted, Math.min(p.getStockQuantity(), PricingConfig.MAX_QTY_PER_ITEM));
                    if (qty <= 0) continue;
                    if (existing == null) {
                        mine.getItems().add(new CartItem(mine, p, qty));
                    } else {
                        existing.setQuantity(qty);
                    }
                }
                mine.touch();
            }
            s.remove(guest);
            return null;
        });
    }

    // ---------------- checkout ----------------

    /**
     * Converts the user's cart into a confirmed order: locks each product row, re-checks stock,
     * decrements stock, stores lines at current prices with GST and delivery, and empties the cart.
     * Records the payment method (Cash on Delivery: payment PENDING until delivered) and the
     * delivery address. Returns the new order id.
     */
    public long placeOrder(long userId, PaymentMethod method, DeliveryAddress address) throws CartException {
        return inTransaction(s -> {
            Cart cart = findCart(s, CartOwner.user(userId));
            if (cart == null || cart.getItems().isEmpty()) {
                throw new CartException("Your cart is empty.");
            }
            CustomerOrder order = new CustomerOrder(s.getReference(User.class, userId));
            List<CartSummary.Line> lines = new ArrayList<>();
            List<String> problems = new ArrayList<>();
            List<CartItem> cartItems = new ArrayList<>(cart.getItems());
            // Lock products in id order (as cancellations do), so concurrent transactions can't deadlock.
            cartItems.sort(java.util.Comparator.comparing(i -> i.getProduct().getId()));
            for (CartItem item : cartItems) {
                // Lock the product row so two checkouts can't sell the same last unit.
                Product p = s.find(Product.class, item.getProduct().getId(), LockModeType.PESSIMISTIC_WRITE);
                if (p.getStockQuantity() < item.getQuantity()) {
                    problems.add(p.getStockQuantity() == 0 ? p.getName() + " is out of stock"
                            : "only " + p.getStockQuantity() + " of " + p.getName() + " left");
                    continue;
                }
                p.setStockQuantity(p.getStockQuantity() - item.getQuantity());
                order.addItem(p, item.getQuantity(), p.getPrice());
                lines.add(new CartSummary.Line(p.getId(), p.getName(), p.getImageUrl(), p.getPrice(),
                        item.getQuantity(), p.getStockQuantity() + item.getQuantity()));
            }
            if (!problems.isEmpty()) {
                throw new CartException("Some items are no longer available: " + String.join("; ", problems)
                        + ". Please update your cart.");
            }
            CartSummary summary = CartSummary.of(lines);
            order.setCharges(summary.getSubtotal(), summary.getTaxRate(), summary.getTaxAmount(),
                    summary.getDeliveryFee(), summary.getTotal());
            if (method == PaymentMethod.COD && !summary.isCodAvailable()) {
                throw new CartException("Cash on Delivery is available for orders up to ₹"
                        + PricingConfig.COD_MAX_AMOUNT.toPlainString() + ". Please reduce your cart.");
            }
            order.setPaymentMethod(method);
            order.setPaymentStatus(PaymentStatus.PENDING); // COD: collected by the delivery partner
            order.setDeliveryAddress(address);
            s.persist(order);
            cart.getItems().clear();
            cart.touch();
            return order.getId();
        });
    }

    // ---------------- helpers ----------------

    private Cart findCart(Session s, CartOwner owner) {
        String where = owner.isGuest() ? "c.guestToken = :o" : "c.user.id = :o";
        return s.createQuery("""
                        SELECT DISTINCT c FROM Cart c
                        LEFT JOIN FETCH c.items i
                        LEFT JOIN FETCH i.product
                        WHERE """ + " " + where, Cart.class)
                .setParameter("o", owner.isGuest() ? owner.guestToken() : owner.userId())
                .uniqueResult();
    }

    private Cart findOrCreateCart(Session s, CartOwner owner) {
        Cart cart = findCart(s, owner);
        if (cart == null) {
            cart = owner.isGuest() ? Cart.forGuest(owner.guestToken())
                    : Cart.forUser(s.getReference(User.class, owner.userId()));
            s.persist(cart);
        }
        return cart;
    }

    private static void checkStock(Product p, int wanted, int alreadyInCart) throws CartException {
        if (p.getStockQuantity() <= 0) {
            throw new CartException(p.getName() + " is out of stock.");
        }
        if (wanted > p.getStockQuantity()) {
            throw new CartException("Only " + p.getStockQuantity() + " of " + p.getName() + " in stock"
                    + (alreadyInCart > 0 ? " (you already have " + alreadyInCart + " in your cart)." : "."));
        }
        if (wanted > PricingConfig.MAX_QTY_PER_ITEM) {
            throw new CartException("You can order at most " + PricingConfig.MAX_QTY_PER_ITEM + " of one product.");
        }
    }
}
