package com.ecommerce.util;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import com.ecommerce.common.config.AppConfig;


/**
 * Lazily-initialised, thread-safe singleton holder for the Hibernate SessionFactory.
 * Settings come from hibernate.cfg.xml; its URL is filled in with DB_HOST, DB_PORT and DB_NAME.
 * DB_URL, DB_USER and DB_PASSWORD from environment variables or .env override the connection settings.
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
        // Fill in ${DB_HOST} etc., whether the URL came from DB_URL or from hibernate.cfg.xml.
        String url = _configuration.getProperty("hibernate.connection.url");
        _configuration.setProperty("hibernate.connection.url", AppConfig.resolve(url));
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
