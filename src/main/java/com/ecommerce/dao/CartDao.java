package com.ecommerce.dao;

import java.util.List;

import jakarta.persistence.PersistenceException;

import com.ecommerce.dao.interfaces.CartDaoInterface;
import com.ecommerce.dto.order.CartItemResponseDto;
import com.ecommerce.models.order.Cart;
import com.ecommerce.util.DataAccessException;
import com.ecommerce.util.Transactions;

/** {@link CartDaoInterface} using Hibernate. */
public class CartDao implements CartDaoInterface {

    @Override
    public List<CartItemResponseDto> findItemsByUserId(long userId) {
        try {
            return toItemDtos(find("c.user.id = :o", userId));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the cart items of user " + userId, _exception);
        }
    }

    @Override
    public List<CartItemResponseDto> findItemsByGuestToken(String token) {
        try {
            return toItemDtos(find("c.guestToken = :o", token));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the items of a guest cart", _exception);
        }
    }

    @Override
    public Cart findByUserId(long userId) {
        try {
            return find("c.user.id = :o", userId);
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the cart of user " + userId, _exception);
        }
    }

    @Override
    public Cart findByGuestToken(String token) {
        try {
            return find("c.guestToken = :o", token);
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load a guest cart", _exception);
        }
    }

    @Override
    public long countUnitsByUserId(long userId) {
        try {
            return countUnits("i.cart.user.id = :o", userId);
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not count the cart items of user " + userId, _exception);
        }
    }

    @Override
    public long countUnitsByGuestToken(String token) {
        try {
            return countUnits("i.cart.guestToken = :o", token);
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not count the items of a guest cart", _exception);
        }
    }

    @Override
    public void save(Cart cart) {
        try {
            Transactions.write(_session -> {
                _session.persist(cart);
                return null;
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not save the cart", _exception);
        }
    }

    @Override
    public void delete(Cart cart) {
        try {
            Transactions.write(_session -> {
                _session.remove(cart);
                return null;
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not delete cart " + cart.getId(), _exception);
        }
    }

    /** find() has loaded the lines and products, so this needs no open session. */
    private static List<CartItemResponseDto> toItemDtos(Cart cart) {
        if (cart == null) {
            return List.of();
        } else {
            return cart.getItems().stream().map(CartItemResponseDto::fromEntity).toList();
        }
    }

    /** where is always one of the fixed conditions above, never user input. */
    private static Cart find(String where, Object owner) {
        return Transactions.read(_session -> _session.createQuery("""
                        SELECT DISTINCT c FROM Cart c
                        LEFT JOIN FETCH c.items i
                        LEFT JOIN FETCH i.product
                        WHERE """ + " " + where, Cart.class)
                .setParameter("o", owner).uniqueResult());
    }

    private static long countUnits(String where, Object owner) {
        return Transactions.read(_session -> _session.createQuery(
                        "SELECT coalesce(sum(i.quantity), 0) FROM CartItem i WHERE " + where, Long.class)
                .setParameter("o", owner).getSingleResult());
    }
}
