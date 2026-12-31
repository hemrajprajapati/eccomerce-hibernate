package com.ecommerce.dao;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;

import com.ecommerce.dao.interfaces.UserDaoInterface;
import com.ecommerce.dto.auth.UserCredentialsDto;
import com.ecommerce.dto.auth.UserReportRowResponseDto;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.models.auth.User;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.models.order.OrderStatus;
import com.ecommerce.util.DataAccessException;
import com.ecommerce.util.Transactions;

/** {@link UserDaoInterface} using Hibernate. */
public class UserDao implements UserDaoInterface {

    @Override
    public UserResponseDto findById(long id) {
        try {
            return Transactions.read(_session -> toResponseDto(_session.createQuery(
                            "FROM User u LEFT JOIN FETCH u.supervisor WHERE u.id = :id", User.class)
                    .setParameter("id", id).uniqueResult()));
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
    public UserResponseDto findByEmail(String email) {
        try {
            return Transactions.read(_session -> toResponseDto(selectByEmail(_session, email)));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load a user by email", _exception);
        }
    }

    @Override
    public UserCredentialsDto findCredentialsByEmail(String email) {
        try {
            return Transactions.read(_session -> {
                User _user = selectByEmail(_session, email);
                if (_user == null) {
                    return null;
                } else {
                    return UserCredentialsDto.fromEntity(_user);
                }
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load a user's credentials by email", _exception);
        }
    }

    @Override
    public String findVerifiedPhone(long userId) {
        try {
            return Transactions.read(_session -> _session.createQuery(
                            "SELECT u.verifiedPhone FROM User u WHERE u.id = :id", String.class)
                    .setParameter("id", userId).uniqueResult());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the verified phone of user " + userId, _exception);
        }
    }

    @Override
    public UserResponseDto findBySocialId(AuthProvider provider, String socialId) {
        try {
            return Transactions.read(_session -> toResponseDto(_session.createQuery(
                            "FROM User u WHERE u." + socialField(provider) + " = :sid", User.class)
                    .setParameter("sid", socialId).uniqueResult()));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load a user by " + provider + " ID", _exception);
        }
    }

    @Override
    public List<UserResponseDto> findByUserTypes(Collection<UserType> types) {
        try {
            return Transactions.read(_session -> _session.createQuery(
                            "FROM User u LEFT JOIN FETCH u.supervisor WHERE u.userType IN :types ORDER BY u.fullName",
                            User.class)
                    .setParameter("types", types).list().stream().map(UserResponseDto::fromEntity).toList());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the users of types " + types, _exception);
        }
    }

    @Override
    public List<UserResponseDto> findBySupervisorId(long supervisorId) {
        try {
            return Transactions.read(_session -> _session.createQuery(
                            "FROM User u LEFT JOIN FETCH u.supervisor WHERE u.supervisor.id = :sid ORDER BY u.fullName",
                            User.class)
                    .setParameter("sid", supervisorId).list().stream().map(UserResponseDto::fromEntity).toList());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the team of user " + supervisorId, _exception);
        }
    }

    @Override
    public List<UserResponseDto> findRecent(int limit) {
        try {
            return Transactions.read(_session -> _session.createQuery("FROM User u ORDER BY u.createdAt DESC", User.class)
                    .setMaxResults(limit).list().stream().map(UserResponseDto::fromEntity).toList());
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
    public UserResponseDto save(User _user) {
        try {
            return Transactions.write(_session -> {
                _session.persist(_user);
                return UserResponseDto.fromEntity(_user);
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
    public List<UserReportRowResponseDto> findForReport(String search, UserType userType, LocalDateTime from, LocalDateTime to) {
        try {
            StringBuilder hql = new StringBuilder("""
                    SELECT new com.ecommerce.dto.auth.UserReportRowResponseDto(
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
                var _query = _session.createQuery(hql.toString(), UserReportRowResponseDto.class)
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

    private static User selectByEmail(Session _session, String email) {
        return _session.createQuery("FROM User u WHERE lower(u.email) = :email", User.class)
                .setParameter("email", email).uniqueResult();
    }

    private static UserResponseDto toResponseDto(User _user) {
        if (_user == null) {
            return null;
        } else {
            return UserResponseDto.fromEntity(_user);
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
