package com.ecommerce.repositories;

import java.util.Optional;

import com.ecommerce.dao.CartDaoImpl;
import com.ecommerce.dao.UserDaoImpl;
import com.ecommerce.dao.interfaces.CartDao;
import com.ecommerce.dao.interfaces.UserDao;
import com.ecommerce.models.order.Cart;
import com.ecommerce.models.order.CartOwner;
import com.ecommerce.repositories.interfaces.CartRepository;

/** {@link CartRepository} backed by {@link CartDao}, which has the queries. */
public class CartRepositoryImpl implements CartRepository {

    private final CartDao cartDao = new CartDaoImpl();
    private final UserDao userDao = new UserDaoImpl();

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
