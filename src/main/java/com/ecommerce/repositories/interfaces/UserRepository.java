package com.ecommerce.repositories.interfaces;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.models.auth.User;
import com.ecommerce.models.auth.UserReportRow;
import com.ecommerce.models.auth.UserType;

/** Stored users. Emails are matched ignoring case. */
public interface UserRepository {

    Optional<User> findById(long id);

    /** A stand-in for the user, for linking a new row to them. Call inside a transaction. */
    User getReference(long id);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** The account linked to this Facebook or Google user ID. */
    Optional<User> findBySocialId(AuthProvider provider, String socialId);

    List<User> findByUserType(UserType type);

    /** Every staff type, with their supervisor loaded. */
    List<User> findStaff();

    List<User> findBySupervisor(long supervisorId);

    Optional<Long> findSupervisorId(long userId);

    List<User> findRecent(int limit);

    List<UserReportRow> findForReport(String search, UserType userType, LocalDateTime from, LocalDateTime to);

    long countByUserType(UserType type);

    long countStaff();

    long countRegisteredSince(LocalDateTime since);

    void save(User _user);

    void updateSocialId(long userId, AuthProvider provider, String socialId);

    void updateVerifiedPhone(long userId, String phone);

    void updateUserType(long userId, UserType type);

    /** supervisorId null clears it. */
    void updateSupervisor(long userId, Long supervisorId);

    void updateActive(long userId, boolean active);

    /** Returns true if a user with this email existed and their password was updated. */
    boolean updatePasswordHash(String email, String passwordHash);
}
