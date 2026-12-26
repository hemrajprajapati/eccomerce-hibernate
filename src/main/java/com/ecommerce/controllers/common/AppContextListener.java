package com.ecommerce.controllers.common;

import java.math.BigDecimal;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import com.ecommerce.common.config.AppConfig;
import com.ecommerce.services.PermissionService;
import com.ecommerce.services.PricingService;
import com.ecommerce.services.ProductService;
import com.ecommerce.services.UserService;
import com.ecommerce.dto.product.ProductRequestDto;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.util.HibernateUtil;

/** Initialises Hibernate at startup, seeds sample products, and closes it on shutdown. */
@WebListener
public class AppContextListener implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(AppContextListener.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent _servletContextEvent) {
        try {
            boolean seeded = new ProductService().seedIfEmpty(List.of(
                    new ProductRequestDto("Wireless Headphones", "Noise-cancelling over-ear headphones with 30h battery.",
                            new BigDecimal("129.99"), "https://picsum.photos/seed/headphones/400/300", 50),
                    new ProductRequestDto("Smart Watch", "Fitness tracking, heart-rate monitor and notifications.",
                            new BigDecimal("199.00"), "https://picsum.photos/seed/watch/400/300", 50),
                    new ProductRequestDto("Leather Backpack", "Handcrafted backpack with a padded laptop sleeve.",
                            new BigDecimal("89.50"), "https://picsum.photos/seed/backpack/400/300", 50),
                    new ProductRequestDto("Mechanical Keyboard", "Hot-swappable switches with RGB backlight.",
                            new BigDecimal("74.95"), "https://picsum.photos/seed/keyboard/400/300", 50),
                    new ProductRequestDto("Coffee Maker", "12-cup programmable drip coffee maker.",
                            new BigDecimal("59.99"), "https://picsum.photos/seed/coffee/400/300", 50),
                    new ProductRequestDto("Running Shoes", "Lightweight, breathable shoes for daily training.",
                            new BigDecimal("110.00"), "https://picsum.photos/seed/shoes/400/300", 50)
            ));
            if (seeded) {
                LOG.info("Seeded sample products.");
            }
            ensureAdmin();
            new PermissionService().loadOrSeed(); // user_type_permissions -> PermissionMatrix
            new PricingService().loadOrSeed(); // pricing_settings -> PricingConfig
            LOG.info("Hibernate initialised and connected to PostgreSQL.");
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Could not initialise the database. Check hibernate.cfg.xml "
                    + "or the DB_URL / DB_USER / DB_PASSWORD environment variables.", _exception);
        }
    }

    /**
     * Creates the admin account from ADMIN_EMAIL / ADMIN_PASSWORD (environment variables or .env).
     * If that email is already registered, the account is promoted to ADMIN; its password is left unchanged.
     */
    private void ensureAdmin() {
        String email = setting("ADMIN_EMAIL");
        String password = setting("ADMIN_PASSWORD");
        if (email == null) {
            LOG.info("ADMIN_EMAIL not set; no admin account created.");
            return;
        }
        UserService userService = new UserService();
        email = email.trim().toLowerCase();
        var existing = userService.findByEmail(email);
        if (existing.isPresent()) {
            if (!existing.get().isAdmin()) {
                userService.promoteToAdmin(existing.get().getId());
                LOG.info("Promoted " + email + " to ADMIN.");
            }
        } else if (password == null || password.length() < 6) {
            LOG.warning("ADMIN_PASSWORD missing or shorter than 6 characters; admin account not created.");
        } else {
            String name = setting("ADMIN_NAME");
            if (name == null) {
                name = "Admin";
            }
            userService.createBackOfficeUser(name, email, password, UserType.ADMIN);
            LOG.info("Created admin account " + email + ".");
        }
    }

    private static String setting(String key) {
        return AppConfig.get(key, null);
    }

    @Override
    public void contextDestroyed(ServletContextEvent _servletContextEvent) {
        HibernateUtil.shutdown();
    }
}
