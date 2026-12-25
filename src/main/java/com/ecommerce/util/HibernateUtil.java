package com.ecommerce.util;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

/**
 * Lazily-initialised, thread-safe singleton holder for the Hibernate SessionFactory.
 * Settings come from hibernate.cfg.xml; DB_URL, DB_USER and DB_PASSWORD
 * environment variables (or -D system properties) override the connection settings.
 */
public final class HibernateUtil {

    private static volatile SessionFactory sessionFactory;

    private HibernateUtil() {
    }

    public static SessionFactory getSessionFactory() {
        SessionFactory sf = sessionFactory;
        if (sf == null) {
            synchronized (HibernateUtil.class) {
                sf = sessionFactory;
                if (sf == null) {
                    sessionFactory = sf = buildSessionFactory();
                }
            }
        }
        return sf;
    }

    private static SessionFactory buildSessionFactory() {
        Configuration cfg = new Configuration().configure("hibernate.cfg.xml");
        override(cfg, "hibernate.connection.url", "DB_URL");
        override(cfg, "hibernate.connection.username", "DB_USER");
        override(cfg, "hibernate.connection.password", "DB_PASSWORD");
        return cfg.buildSessionFactory();
    }

    private static void override(Configuration cfg, String property, String key) {
        String value = System.getProperty(key, System.getenv(key));
        if (value != null && !value.isBlank()) {
            cfg.setProperty(property, value);
        }
    }

    public static synchronized void shutdown() {
        if (sessionFactory != null) {
            sessionFactory.close();
            sessionFactory = null;
        }
    }
}
