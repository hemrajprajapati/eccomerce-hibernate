package com.ecommerce.util;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.Transaction;

/**
 * Runs database work in a Hibernate session.
 *
 * <p>A service wraps several repository calls in {@link #run} to make them one transaction: every DAO call
 * made inside it, on the same thread, joins that transaction. A DAO called on its own gets a session (and,
 * for writes, a transaction) just for that call.</p>
 */
public final class Transactions {

    /** Work that needs the session (DAOs). */
    @FunctionalInterface
    public interface SessionWork<T, E extends Exception> {
        T apply(Session session) throws E;
    }

    /** Work made of repository calls (services). */
    @FunctionalInterface
    public interface Work<T, E extends Exception> {
        T run() throws E;
    }

    private static final ThreadLocal<Session> CURRENT = new ThreadLocal<>();

    private Transactions() {
    }

    /** Runs work in one transaction; commits at the end, rolls back on any exception. */
    public static <T, E extends Exception> T run(Work<T, E> work) throws E {
        try {
            return write(_session -> work.run());
        } catch (PersistenceException _exception) { // e.g. the commit failed, after the DAO calls had returned
            throw new DataAccessException("Could not complete the transaction", _exception);
        }
    }

    /** For DAO writes: joins the running transaction, or runs in a new one. */
    public static <T, E extends Exception> T write(SessionWork<T, E> work) throws E {
        Session joined = CURRENT.get();
        if (joined != null) return work.apply(joined);

        Session session = HibernateUtil.getSessionFactory().openSession();
        Transaction _transaction = null;
        try {
            _transaction = session.beginTransaction();
            CURRENT.set(session);
            T result = work.apply(session);
            _transaction.commit();
            return result;
        } catch (Throwable _exception) {
            if (_transaction != null && _transaction.isActive()) _transaction.rollback(); // session still open here
            throw _exception;
        } finally {
            CURRENT.remove();
            session.close();
        }
    }

    /** For DAO reads: uses the running transaction's session, or a new one closed afterwards. */
    public static <T, E extends Exception> T read(SessionWork<T, E> work) throws E {
        Session joined = CURRENT.get();
        if (joined != null) return work.apply(joined);
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return work.apply(session);
        }
    }

    /** For DAO calls that only make sense inside a transaction, such as locking a row. */
    public static Session required() {
        Session session = CURRENT.get();
        if (session == null) throw new IllegalStateException("Call this inside Transactions.run(...)");
        return session;
    }
}
