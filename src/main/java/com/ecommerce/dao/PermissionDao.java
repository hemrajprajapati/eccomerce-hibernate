package com.ecommerce.dao;

import com.ecommerce.model.Permission;
import com.ecommerce.model.PermissionMatrix;
import com.ecommerce.model.UserType;
import com.ecommerce.model.UserTypePermission;
import com.ecommerce.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Reads and writes user_type_permissions and keeps {@link PermissionMatrix} in step with it. */
public class PermissionDao {

    /** Loads the table into PermissionMatrix; seeds the defaults first if the table is empty. */
    public void loadOrSeed() {
        if (count() == 0) {
            save(defaults());
        }
        PermissionMatrix.replace(readAll());
    }

    /** Replaces every staff type's permissions with the given matrix, then refreshes the cache. */
    public void save(Map<UserType, Set<Permission>> matrix) {
        Transaction tx = null;
        Session session = HibernateUtil.getSessionFactory().openSession();
        try {
            tx = session.beginTransaction();
            session.createMutationQuery("DELETE FROM UserTypePermission").executeUpdate();
            for (UserType t : UserType.staffTypes()) {
                for (Permission p : matrix.getOrDefault(t, Set.of())) {
                    if (p != Permission.MANAGE_STAFF) {
                        session.persist(new UserTypePermission(t, p));
                    }
                }
            }
            tx.commit();
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) tx.rollback(); // session still open here
            throw e;
        } finally {
            session.close();
        }
        PermissionMatrix.replace(readAll());
    }

    public static Map<UserType, Set<Permission>> defaults() {
        Map<UserType, Set<Permission>> m = new EnumMap<>(UserType.class);
        for (UserType t : UserType.staffTypes()) {
            m.put(t, EnumSet.copyOf(t.getDefaultPermissions()));
        }
        return m;
    }

    private Map<UserType, Set<Permission>> readAll() {
        Map<UserType, Set<Permission>> m = new EnumMap<>(UserType.class);
        for (UserType t : UserType.staffTypes()) m.put(t, EnumSet.noneOf(Permission.class));
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            for (UserTypePermission row : session.createQuery("FROM UserTypePermission", UserTypePermission.class).list()) {
                if (m.containsKey(row.getUserType())) {
                    m.get(row.getUserType()).add(row.getPermission());
                }
            }
        }
        return m;
    }

    private long count() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("SELECT count(r) FROM UserTypePermission r", Long.class).getSingleResult();
        }
    }
}
