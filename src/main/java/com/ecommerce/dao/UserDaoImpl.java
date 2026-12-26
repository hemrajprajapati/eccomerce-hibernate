package com.ecommerce.dao;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import jakarta.persistence.PersistenceException;

import com.ecommerce.dao.interfaces.UserDao;
import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.models.auth.User;
import com.ecommerce.models.auth.UserReportRow;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.models.order.OrderStatus;
import com.ecommerce.util.DataAccessException;
import com.ecommerce.util.Transactions;

/** {@link UserDao} using Hibernate. */
public class UserDaoImpl implements UserDao {

    @Override
    public User findById(long id) {
        try {
            return Transactions.read(_session -> _session.get(User.class, id));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load user " + id, _exception);
        }
    }

    @Override
    public User getReference(long id) {
        try {
            return Transactions.required().getReference(User.class, id);
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not reference user " + id, _exception);
        }
    }

    @Override
    public User findByEmail(String email) {
        try {
            return Transactions.read(_session -> _session.createQuery("FROM User u WHERE lower(u.email) = :email", User.class)
                    .setParameter("email", email).uniqueResult());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load a user by email", _exception);
        }
    }

    @Override
    public User findBySocialId(AuthProvider provider, String socialId) {
        try {
            return Transactions.read(_session -> _session.createQuery(
                            "FROM User u WHERE u." + socialField(provider) + " = :sid", User.class)
                    .setParameter("sid", socialId).uniqueResult());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load a user by " + provider + " ID", _exception);
        }
    }

    @Override
    public List<User> findByUserTypes(Collection<UserType> types) {
        try {
            return Transactions.read(_session -> _session.createQuery(
                            "FROM User u LEFT JOIN FETCH u.supervisor WHERE u.userType IN :types ORDER BY u.fullName",
                            User.class)
                    .setParameter("types", types).list());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the users of types " + types, _exception);
        }
    }

    @Override
    public List<User> findBySupervisorId(long supervisorId) {
        try {
            return Transactions.read(_session -> _session.createQuery(
                            "FROM User u LEFT JOIN FETCH u.supervisor WHERE u.supervisor.id = :sid ORDER BY u.fullName",
                            User.class)
                    .setParameter("sid", supervisorId).list());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the team of user " + supervisorId, _exception);
        }
    }

    @Override
    public List<User> findRecent(int limit) {
        try {
            return Transactions.read(_session -> _session.createQuery("FROM User u ORDER BY u.createdAt DESC", User.class)
                    .setMaxResults(limit).list());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the newest users", _exception);
        }
    }

    @Override
    public Long findSupervisorId(long userId) {
        try {
            return Transactions.read(_session -> _session.createQuery("SELECT u.supervisor.id FROM User u WHERE u.id = :id", Long.class)
                    .setParameter("id", userId).uniqueResult());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the supervisor of user " + userId, _exception);
        }
    }

    @Override
    public long countByUserTypes(Collection<UserType> types) {
        try {
            return Transactions.read(_session -> _session.createQuery("SELECT count(u) FROM User u WHERE u.userType IN :types", Long.class)
                    .setParameter("types", types).getSingleResult());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not count the users of types " + types, _exception);
        }
    }

    @Override
    public long countRegisteredSince(LocalDateTime since) {
        try {
            return Transactions.read(_session -> _session.createQuery("SELECT count(u) FROM User u WHERE u.createdAt >= :since", Long.class)
                    .setParameter("since", since).getSingleResult());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not count the users registered since " + since, _exception);
        }
    }

    @Override
    public void save(User _user) {
        try {
            Transactions.write(_session -> {
                _session.persist(_user);
                return null;
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not save the user", _exception);
        }
    }

    @Override
    public void updateSocialId(long userId, AuthProvider provider, String socialId) {
        update(userId, socialField(provider), socialId);
    }

    @Override
    public void updateVerifiedPhone(long userId, String phone) {
        update(userId, "verifiedPhone", phone);
    }

    @Override
    public void updateUserType(long userId, UserType userType) {
        update(userId, "userType", userType);
    }

    @Override
    public void updateActive(long userId, boolean active) {
        update(userId, "active", active);
    }

    @Override
    public void updateSupervisor(long userId, Long supervisorId) {
        try {
            Transactions.write(_session -> {
                User _user = _session.get(User.class, userId);
                if (_user != null) {
                    User _supervisor;
                    if (supervisorId == null) {
                        _supervisor = null;
                    } else {
                        _supervisor = _session.get(User.class, supervisorId);
                    }
                    _user.setSupervisor(_supervisor);
                }
                return null;
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not update the supervisor of user " + userId, _exception);
        }
    }

    @Override
    public int updatePasswordHash(String email, String passwordHash) {
        try {
            return Transactions.write(_session -> _session.createMutationQuery(
                            "UPDATE User u SET u.passwordHash = :hash, u.updatedAt = local datetime WHERE lower(u.email) = :email")
                    .setParameter("hash", passwordHash).setParameter("email", email).executeUpdate());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not update a password", _exception);
        }
    }

    @Override
    public List<UserReportRow> findForReport(String search, UserType userType, LocalDateTime from, LocalDateTime to) {
        try {
            StringBuilder hql = new StringBuilder("""
                    SELECT new com.ecommerce.models.auth.UserReportRow(
                        u.id, u.fullName, u.email, u.userType, u.createdAt, count(o.id), sum(o.totalAmount))
                    FROM User u
                    LEFT JOIN CustomerOrder o ON o.user = u AND o.status <> :cancelled
                    WHERE 1 = 1""");
            boolean hasSearch = search != null && !search.isBlank();
            if (hasSearch) {
                hql.append(" AND (lower(u.fullName) LIKE :q OR lower(u.email) LIKE :q)");
            }
            if (userType != null) {
                hql.append(" AND u.userType = :userType");
            }
            if (from != null) {
                hql.append(" AND u.createdAt >= :from");
            }
            if (to != null) {
                hql.append(" AND u.createdAt < :to");
            }
            hql.append(" GROUP BY u.id, u.fullName, u.email, u.userType, u.createdAt ORDER BY u.createdAt DESC");

            return Transactions.read(_session -> {
                var _query = _session.createQuery(hql.toString(), UserReportRow.class)
                        .setParameter("cancelled", OrderStatus.CANCELLED);
                if (hasSearch) {
                    _query.setParameter("q", "%" + search.trim().toLowerCase() + "%");
                }
                if (userType != null) {
                    _query.setParameter("userType", userType);
                }
                if (from != null) {
                    _query.setParameter("from", from);
                }
                if (to != null) {
                    _query.setParameter("to", to);
                }
                return _query.list();
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the user report", _exception);
        }
    }

    /** Sets one column. field is always a fixed name from this class, never user input. */
    private static void update(long userId, String field, Object value) {
        try {
            Transactions.write(_session -> _session.createMutationQuery(
                            "UPDATE User u SET u." + field + " = :v, u.updatedAt = local datetime WHERE u.id = :id")
                    .setParameter("v", value).setParameter("id", userId).executeUpdate());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not update " + field + " of user " + userId, _exception);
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
}
