package com.ecommerce.dao.interfaces;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.models.auth.User;
import com.ecommerce.models.auth.UserReportRow;
import com.ecommerce.models.auth.UserType;

/** Queries on the users table. Methods returning one user return null if there is none. */
public interface UserDao {

    User findById(long id);

    /** A stand-in for the user, for setting a foreign key without loading the row. */
    User getReference(long id);

    /** email must be lower case. */
    User findByEmail(String email);

    User findBySocialId(AuthProvider provider, String socialId);

    /** Users of these types, by name, with their supervisor loaded. */
    List<User> findByUserTypes(Collection<UserType> types);

    /** Users with this supervisor, by name, with the supervisor loaded. */
    List<User> findBySupervisorId(long supervisorId);

    /** Newest first. */
    List<User> findRecent(int limit);

    /** Supervisor's ID for a user, or null (avoids loading the lazy association). */
    Long findSupervisorId(long userId);

    long countByUserTypes(Collection<UserType> types);

    long countRegisteredSince(LocalDateTime since);

    void save(User _user);

    void updateSocialId(long userId, AuthProvider provider, String socialId);

    void updateVerifiedPhone(long userId, String phone);

    void updateUserType(long userId, UserType userType);

    void updateActive(long userId, boolean active);

    /** supervisorId null clears it. */
    void updateSupervisor(long userId, Long supervisorId);

    /** email must be lower case. Returns the number of users changed. */
    int updatePasswordHash(String email, String passwordHash);

    /**
     * Users with their order count and spend (cancelled orders excluded).
     * Every filter is optional: search matches name or email, from/to bound the registration date.
     */
    List<UserReportRow> findForReport(String search, UserType userType, LocalDateTime from, LocalDateTime to);
}
