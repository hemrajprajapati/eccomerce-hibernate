package com.ecommerce.dao;

import com.ecommerce.model.AuthProvider;
import com.ecommerce.model.OrderStatus;
import com.ecommerce.model.UserType;
import com.ecommerce.model.User;
import com.ecommerce.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class UserDao {

    public Optional<User> findByEmail(String email) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("FROM User u WHERE lower(u.email) = :email", User.class)
                    .setParameter("email", email.trim().toLowerCase())
                    .uniqueResultOptional();
        }
    }

    /** Finds the account linked to this Facebook or Google user ID. */
    public Optional<User> findBySocialId(AuthProvider provider, String socialId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("FROM User u WHERE u." + socialField(provider) + " = :sid", User.class)
                    .setParameter("sid", socialId)
                    .uniqueResultOptional();
        }
    }

    /** Links a Facebook or Google ID to an existing account (e.g. one registered with email + password). */
    public void linkSocialId(long userId, AuthProvider provider, String socialId) {
        Transaction tx = null;
        Session session = HibernateUtil.getSessionFactory().openSession();
        try {
            tx = session.beginTransaction();
            session.createMutationQuery("UPDATE User u SET u." + socialField(provider) + " = :sid WHERE u.id = :id")
                    .setParameter("sid", socialId).setParameter("id", userId).executeUpdate();
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) tx.rollback(); // session still open here
            throw e;
        } finally {
            session.close();
        }
    }

    /** Entity field per provider: a fixed whitelist, never user input. */
    private static String socialField(AuthProvider provider) {
        return switch (provider) {
            case FACEBOOK -> "facebookId";
            case GOOGLE -> "googleId";
            case LOCAL -> throw new IllegalArgumentException("LOCAL has no social ID");
        };
    }

    public Optional<User> findById(long id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return Optional.ofNullable(session.get(User.class, id));
        }
    }

    /** All staff (any staff user_type), with their supervisor loaded. */
    public List<User> findStaff() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery(
                            "FROM User u LEFT JOIN FETCH u.supervisor WHERE u.userType IN :types ORDER BY u.fullName",
                            User.class)
                    .setParameter("types", UserType.staffTypes())
                    .list();
        }
    }

    /** Staff supervised by this user (a Sales Manager's team). */
    public List<User> findTeam(long supervisorId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery(
                            "FROM User u LEFT JOIN FETCH u.supervisor WHERE u.supervisor.id = :sid ORDER BY u.fullName",
                            User.class)
                    .setParameter("sid", supervisorId)
                    .list();
        }
    }

    public List<User> findByUserType(UserType type) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("FROM User u WHERE u.userType = :t ORDER BY u.fullName", User.class)
                    .setParameter("t", type).list();
        }
    }

    /** supervisorId null clears it. */
    public void setSupervisor(long userId, Long supervisorId) {
        Transaction tx = null;
        Session session = HibernateUtil.getSessionFactory().openSession();
        try {
            tx = session.beginTransaction();
            User u = session.get(User.class, userId);
            if (u != null) {
                u.setSupervisor(supervisorId == null ? null : session.get(User.class, supervisorId));
            }
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) tx.rollback(); // session still open here
            throw e;
        } finally {
            session.close();
        }
    }

    /** Supervisor's ID for a user, or null (avoids loading the lazy association). */
    public Long findSupervisorId(long userId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("SELECT u.supervisor.id FROM User u WHERE u.id = :id", Long.class)
                    .setParameter("id", userId).uniqueResult();
        }
    }

    public long countStaff() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("SELECT count(u) FROM User u WHERE u.userType IN :types", Long.class)
                    .setParameter("types", UserType.staffTypes())
                    .getSingleResult();
        }
    }

    public void setActive(long userId, boolean active) {
        Transaction tx = null;
        Session session = HibernateUtil.getSessionFactory().openSession();
        try {
            tx = session.beginTransaction();
            session.createMutationQuery("UPDATE User u SET u.active = :a WHERE u.id = :id")
                    .setParameter("a", active).setParameter("id", userId).executeUpdate();
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) tx.rollback(); // session still open here
            throw e;
        } finally {
            session.close();
        }
    }

    public boolean emailExists(String email) {
        return findByEmail(email).isPresent();
    }

    public void save(User user) {
        Transaction tx = null;
        Session session = HibernateUtil.getSessionFactory().openSession();
        try {
            tx = session.beginTransaction();
            session.persist(user);
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) tx.rollback(); // session still open here
            throw e;
        } finally {
            session.close();
        }
    }

    /** Returns true if a user with this email existed and their password was updated. */
    /** Remembers a mobile number the user proved they own (OTP), so later checkouts skip the OTP. */
    public void setVerifiedPhone(long userId, String phone) {
        Transaction tx = null;
        Session session = HibernateUtil.getSessionFactory().openSession();
        try {
            tx = session.beginTransaction();
            session.createMutationQuery("UPDATE User u SET u.verifiedPhone = :p WHERE u.id = :id")
                    .setParameter("p", phone).setParameter("id", userId).executeUpdate();
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) tx.rollback(); // session still open here
            throw e;
        } finally {
            session.close();
        }
    }

    public boolean updatePassword(String email, String newPasswordHash) {
        Transaction tx = null;
        Session session = HibernateUtil.getSessionFactory().openSession();
        try {
            tx = session.beginTransaction();
            int updated = session.createMutationQuery(
                            "UPDATE User u SET u.passwordHash = :hash WHERE lower(u.email) = :email")
                    .setParameter("hash", newPasswordHash)
                    .setParameter("email", email.trim().toLowerCase())
                    .executeUpdate();
            tx.commit();
            return updated > 0;
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) tx.rollback(); // session still open here
            throw e;
        } finally {
            session.close();
        }
    }

    public void updateUserType(long userId, UserType userType) {
        Transaction tx = null;
        Session session = HibernateUtil.getSessionFactory().openSession();
        try {
            tx = session.beginTransaction();
            session.createMutationQuery("UPDATE User u SET u.userType = :userType WHERE u.id = :id")
                    .setParameter("userType", userType).setParameter("id", userId).executeUpdate();
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) tx.rollback(); // session still open here
            throw e;
        } finally {
            session.close();
        }
    }

    public long countByUserType(UserType userType) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("SELECT count(u) FROM User u WHERE u.userType = :userType", Long.class)
                    .setParameter("userType", userType).getSingleResult();
        }
    }

    public long countRegisteredSince(LocalDateTime since) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("SELECT count(u) FROM User u WHERE u.createdAt >= :since", Long.class)
                    .setParameter("since", since).getSingleResult();
        }
    }

    public List<User> findRecent(int limit) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("FROM User u ORDER BY u.createdAt DESC", User.class)
                    .setMaxResults(limit).list();
        }
    }

    /**
     * Users with their order count and spend (cancelled orders excluded).
     * Every filter is optional: search matches name or email, from/to bound the registration date.
     */
    public List<UserReportRow> findForReport(String search, UserType userType, LocalDateTime from, LocalDateTime to) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            StringBuilder hql = new StringBuilder("""
                    SELECT new com.ecommerce.dao.UserReportRow(
                        u.id, u.fullName, u.email, u.userType, u.createdAt, count(o.id), sum(o.totalAmount))
                    FROM User u
                    LEFT JOIN CustomerOrder o ON o.user = u AND o.status <> :cancelled
                    WHERE 1 = 1""");
            boolean hasSearch = search != null && !search.isBlank();
            if (hasSearch) hql.append(" AND (lower(u.fullName) LIKE :q OR lower(u.email) LIKE :q)");
            if (userType != null) hql.append(" AND u.userType = :userType");
            if (from != null) hql.append(" AND u.createdAt >= :from");
            if (to != null) hql.append(" AND u.createdAt < :to");
            hql.append(" GROUP BY u.id, u.fullName, u.email, u.userType, u.createdAt ORDER BY u.createdAt DESC");

            var q = session.createQuery(hql.toString(), UserReportRow.class)
                    .setParameter("cancelled", OrderStatus.CANCELLED);
            if (hasSearch) q.setParameter("q", "%" + search.trim().toLowerCase() + "%");
            if (userType != null) q.setParameter("userType", userType);
            if (from != null) q.setParameter("from", from);
            if (to != null) q.setParameter("to", to);
            return q.list();
        }
    }
}
