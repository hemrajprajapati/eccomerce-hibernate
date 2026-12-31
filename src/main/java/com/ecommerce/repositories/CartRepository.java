package com.ecommerce.repositories;

import java.util.List;
import java.util.Optional;

import com.ecommerce.dao.CartDao;
import com.ecommerce.dao.UserDao;
import com.ecommerce.dao.interfaces.CartDaoInterface;
import com.ecommerce.dao.interfaces.UserDaoInterface;
import com.ecommerce.dto.order.CartItemResponseDto;
import com.ecommerce.models.order.Cart;
import com.ecommerce.models.order.CartOwner;
import com.ecommerce.repositories.interfaces.CartRepositoryInterface;

/** {@link CartRepositoryInterface} backed by {@link CartDaoInterface}, which has the queries. */
public class CartRepository implements CartRepositoryInterface {

    private final CartDaoInterface cartDao = new CartDao();
    private final UserDaoInterface userDao = new UserDao();

    @Override
    public List<CartItemResponseDto> findItems(CartOwner owner) {
        if (owner.isGuest()) {
            return cartDao.findItemsByGuestToken(owner.guestToken());
        } else {
            return cartDao.findItemsByUserId(owner.userId());
        }
    }

    @Override
    public Optional<Cart> find(CartOwner owner) {
        Cart cart;

        if (owner.isGuest()) {
            cart = cartDao.findByGuestToken(owner.guestToken());
        } else {
            cart = cartDao.findByUserId(owner.userId());
        }

        return Optional.ofNullable(cart);
    }

    @Override
    public Cart create(CartOwner owner) {
        Cart newCart;

        if (owner.isGuest()) {
            newCart = Cart.forGuest(owner.guestToken());
        } else {
            newCart = Cart.forUser(userDao.getReference(owner.userId()));
        }

        cartDao.save(newCart);
        return newCart;
    }

    @Override
    public int countUnits(CartOwner owner) {
        long units;

        if (owner.isGuest()) {
            units = cartDao.countUnitsByGuestToken(owner.guestToken());
        } else {
            units = cartDao.countUnitsByUserId(owner.userId());
        }

        return Math.toIntExact(units);
    }

    @Override
    public void delete(Cart cart) {
        cartDao.delete(cart);
    }
}
