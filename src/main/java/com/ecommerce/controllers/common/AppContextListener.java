package com.ecommerce.controllers.common;

import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import com.ecommerce.common.config.AppConfig;
import com.ecommerce.services.PermissionService;
import com.ecommerce.services.PricingService;
import com.ecommerce.services.UserService;
import com.ecommerce.util.HibernateUtil;
import com.ecommerce.util.ParallelQueries;

/** Initialises Hibernate, the admin account, permissions and pricing at startup; closes Hibernate on shutdown. */
@WebListener
public class AppContextListener implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(AppContextListener.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent _servletContextEvent) {
        try {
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
        String name = setting("ADMIN_NAME");
        if (name == null) {
            name = "Admin";
        }
        switch (new UserService().ensureAdmin(email, password, name)) {
            case PROMOTED -> LOG.info("Promoted " + email + " to ADMIN.");
            case CREATED -> LOG.info("Created admin account " + email + ".");
            case PASSWORD_TOO_SHORT ->
                    LOG.warning("ADMIN_PASSWORD missing or shorter than 6 characters; admin account not created.");
            case ALREADY_ADMIN -> { }
        }
    }

    private static String setting(String key) {
        return AppConfig.get(key, null);
    }

    @Override
    public void contextDestroyed(ServletContextEvent _servletContextEvent) {
        ParallelQueries.shutdown();
        HibernateUtil.shutdown();
    }
}
