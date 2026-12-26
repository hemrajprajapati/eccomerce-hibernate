package com.ecommerce.util;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

import com.ecommerce.common.config.AppConfig;

/**
 * Lazily-initialised, thread-safe singleton holder for the Hibernate SessionFactory.
 * Settings come from hibernate.cfg.xml; DB_URL, DB_USER and DB_PASSWORD
 * from environment variables or .env override the connection settings.
 */
public final class HibernateUtil {

    private static volatile SessionFactory sessionFactory;

    private HibernateUtil() {
    }

    public static SessionFactory getSessionFactory() {
        SessionFactory _sessionFactory = sessionFactory;
        if (_sessionFactory == null) {
            synchronized (HibernateUtil.class) {
                _sessionFactory = sessionFactory;
                if (_sessionFactory == null) {
                    sessionFactory = _sessionFactory = buildSessionFactory();
                }
            }
        }
        return _sessionFactory;
    }

    private static SessionFactory buildSessionFactory() {
        Configuration _configuration = new Configuration().configure("hibernate.cfg.xml");
        override(_configuration, "hibernate.connection.url", "DB_URL");
        override(_configuration, "hibernate.connection.username", "DB_USER");
        override(_configuration, "hibernate.connection.password", "DB_PASSWORD");
        return _configuration.buildSessionFactory();
    }

    private static void override(Configuration _configuration, String property, String key) {
        String value = AppConfig.get(key, null);
        if (value != null) {
            _configuration.setProperty(property, value);
        }
    }

    public static synchronized void shutdown() {
        if (sessionFactory != null) {
            sessionFactory.close();
            sessionFactory = null;
        }
    }
}
