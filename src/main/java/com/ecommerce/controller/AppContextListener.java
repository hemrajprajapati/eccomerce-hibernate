package com.ecommerce.controller;

import com.ecommerce.dao.PermissionDao;
import com.ecommerce.dao.ProductDao;
import com.ecommerce.dao.UserDao;
import com.ecommerce.model.UserType;
import com.ecommerce.model.User;
import org.mindrot.jbcrypt.BCrypt;
import com.ecommerce.model.Product;
import com.ecommerce.util.HibernateUtil;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.math.BigDecimal;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Initialises Hibernate at startup, seeds sample products, and closes it on shutdown. */
@WebListener
public class AppContextListener implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(AppContextListener.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        try {
            ProductDao productDao = new ProductDao();
            if (productDao.count() == 0) {
                productDao.saveAll(List.of(
                        new Product("Wireless Headphones", "Noise-cancelling over-ear headphones with 30h battery.",
                                new BigDecimal("129.99"), "https://picsum.photos/seed/headphones/400/300", 50),
                        new Product("Smart Watch", "Fitness tracking, heart-rate monitor and notifications.",
                                new BigDecimal("199.00"), "https://picsum.photos/seed/watch/400/300", 50),
                        new Product("Leather Backpack", "Handcrafted backpack with a padded laptop sleeve.",
                                new BigDecimal("89.50"), "https://picsum.photos/seed/backpack/400/300", 50),
                        new Product("Mechanical Keyboard", "Hot-swappable switches with RGB backlight.",
                                new BigDecimal("74.95"), "https://picsum.photos/seed/keyboard/400/300", 50),
                        new Product("Coffee Maker", "12-cup programmable drip coffee maker.",
                                new BigDecimal("59.99"), "https://picsum.photos/seed/coffee/400/300", 50),
                        new Product("Running Shoes", "Lightweight, breathable shoes for daily training.",
                                new BigDecimal("110.00"), "https://picsum.photos/seed/shoes/400/300", 50)
                ));
                LOG.info("Seeded sample products.");
            }
            ensureAdmin();
            new PermissionDao().loadOrSeed(); // user_type_permissions -> PermissionMatrix
            LOG.info("Hibernate initialised and connected to PostgreSQL.");
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Could not initialise the database. Check hibernate.cfg.xml "
                    + "or the DB_URL / DB_USER / DB_PASSWORD environment variables.", e);
        }
    }

    /**
     * Creates the admin account from ADMIN_EMAIL / ADMIN_PASSWORD (env vars or -D properties).
     * If that email is already registered, the account is promoted to ADMIN; its password is left unchanged.
     */
    private void ensureAdmin() {
        String email = setting("ADMIN_EMAIL");
        String password = setting("ADMIN_PASSWORD");
        if (email == null) {
            LOG.info("ADMIN_EMAIL not set; no admin account created.");
            return;
        }
        UserDao userDao = new UserDao();
        email = email.trim().toLowerCase();
        var existing = userDao.findByEmail(email);
        if (existing.isPresent()) {
            if (!existing.get().isAdmin()) {
                userDao.updateUserType(existing.get().getId(), UserType.ADMIN);
                LOG.info("Promoted " + email + " to ADMIN.");
            }
        } else if (password == null || password.length() < 6) {
            LOG.warning("ADMIN_PASSWORD missing or shorter than 6 characters; admin account not created.");
        } else {
            User admin = new User(setting("ADMIN_NAME") == null ? "Admin" : setting("ADMIN_NAME"), email, BCrypt.hashpw(password, BCrypt.gensalt()));
            admin.setUserType(UserType.ADMIN);
            userDao.save(admin);
            LOG.info("Created admin account " + email + ".");
        }
    }

    private static String setting(String key) {
        String v = System.getProperty(key, System.getenv(key));
        return v == null || v.isBlank() ? null : v;
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        HibernateUtil.shutdown();
    }
}
