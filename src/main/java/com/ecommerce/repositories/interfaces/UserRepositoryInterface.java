package com.ecommerce.repositories.interfaces;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.ecommerce.dto.auth.UserCredentialsDto;
import com.ecommerce.dto.auth.UserReportRowResponseDto;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.models.auth.User;
import com.ecommerce.models.auth.UserType;

/** Stored users. Emails are matched ignoring case. */
public interface UserRepositoryInterface {

    Optional<UserResponseDto> findById(long id);

    /** A stand-in for the user, for linking a new row to them. Call inside a transaction. */
    User getReference(long id);

    Optional<UserResponseDto> findByEmail(String email);

    /** Password hash and linked social IDs, for signing in. */
    Optional<UserCredentialsDto> findCredentialsByEmail(String email);

    /** The mobile number this user proved they own. */
    Optional<String> findVerifiedPhone(long userId);

    boolean existsByEmail(String email);

    /** The account linked to this Facebook or Google user ID. */
    Optional<UserResponseDto> findBySocialId(AuthProvider provider, String socialId);

    List<UserResponseDto> findByUserType(UserType type);

    /** Every staff type, with their supervisor loaded. */
    List<UserResponseDto> findStaff();

    List<UserResponseDto> findBySupervisor(long supervisorId);

    Optional<Long> findSupervisorId(long userId);

    List<UserResponseDto> findRecent(int limit);

    List<UserReportRowResponseDto> findForReport(String search, UserType userType, LocalDateTime from, LocalDateTime to);

    long countByUserType(UserType type);

    long countStaff();

    long countRegisteredSince(LocalDateTime since);

    /** Stores a new user and returns them as a DTO. */
    UserResponseDto save(User _user);

    void updateSocialId(long userId, AuthProvider provider, String socialId);

    void updateVerifiedPhone(long userId, String phone);

    void updateUserType(long userId, UserType type);

    /** supervisorId null clears it. */
    void updateSupervisor(long userId, Long supervisorId);

    void updateActive(long userId, boolean active);

    /** Returns true if a user with this email existed and their password was updated. */
    boolean updatePasswordHash(String email, String passwordHash);
}
