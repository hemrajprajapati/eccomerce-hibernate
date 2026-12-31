package com.ecommerce.services.serviceInterfaces;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.ecommerce.dto.auth.ForgotPasswordRequestDto;
import com.ecommerce.dto.auth.LoginRequestDto;
import com.ecommerce.dto.auth.OtpRequestDto;
import com.ecommerce.dto.auth.PasswordResetRequestDto;
import com.ecommerce.dto.auth.RegisterRequestDto;
import com.ecommerce.dto.auth.StaffCreateRequestDto;
import com.ecommerce.dto.auth.StaffPageResponseDto;
import com.ecommerce.dto.auth.StaffUpdateRequestDto;
import com.ecommerce.dto.auth.UserReportRowResponseDto;
import com.ecommerce.dto.auth.UserReportTotalsResponseDto;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.auth.UserTypeChangeRequestDto;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.services.ValidationException;
import com.ecommerce.util.OAuthProfile;

/**
 * Customer, staff and admin accounts. Takes request DTOs, checks them, and answers with UserResponseDto,
 * never the User entity. Passwords are hashed here and never stored as typed.
 */
public interface UserServiceInterface {

    /** The user, only if they still exist and have not been deactivated. */
    Optional<UserResponseDto> findActiveById(long id);

    /** The mobile number this user proved they own, or null. */
    String findVerifiedPhone(long userId);

    /** All staff, with the possible supervisors, for users who manage staff; for others (Sales Managers) their own team. */
    StaffPageResponseDto findStaffPage(UserResponseDto _user);

    List<UserResponseDto> findRecent(int limit);

    List<UserReportRowResponseDto> findForReport(String search, UserType userType, LocalDateTime from,
            LocalDateTime to);

    /** Totals over these report rows. */
    UserReportTotalsResponseDto calculateReportTotals(List<UserReportRowResponseDto> rows);

    long countByUserType(UserType type);

    long countStaff();

    long countRegisteredSince(LocalDateTime since);

    /** Creates a customer account that signs in with email and password. */
    UserResponseDto register(RegisterRequestDto _registerRequestDto) throws ValidationException;

    /** The account with this email and password. Throws AccountDisabledException if it was deactivated. */
    UserResponseDto login(LoginRequestDto _loginRequestDto) throws ValidationException;

    /**
     * Finds the local account for a Facebook or Google identity:
     * 1. an account already linked to this provider ID;
     * 2. otherwise an account with the same (verified) email, which gets linked;
     * 3. otherwise a new END_USER account without a password.
     * Admin and staff accounts are never linked by email alone. Throws AccountDisabledException if the account was deactivated.
     */
    UserResponseDto loginWithSocial(OAuthProfile profile) throws ValidationException;

    /** Step 1 of a password reset: returns the email if an account has it. */
    String verifyResetEmail(ForgotPasswordRequestDto _forgotPasswordRequestDto) throws ValidationException;

    /** Step 2 of a password reset. verifiedEmail must come from step 1, never from the client. */
    void resetPassword(String verifiedEmail, PasswordResetRequestDto _passwordResetRequestDto)
            throws ValidationException;

    /** The request's mobile number as 10 digits. */
    String validPhone(OtpRequestDto _otpRequestDto) throws ValidationException;

    /** Remembers a mobile number the user proved they own (OTP), so later checkouts skip the OTP. */
    void setVerifiedPhone(long userId, String phone);

    /**
     * Makes sure the admin account set up at startup exists. An account that already has this email is promoted
     * to ADMIN and keeps its password; otherwise one is created if the password has at least 6 characters.
     */
    AdminSetup ensureAdmin(String email, String password, String fullName);

    /** What {@link #ensureAdmin} did. */
    enum AdminSetup { ALREADY_ADMIN, PROMOTED, CREATED, PASSWORD_TOO_SHORT }

    /** Creates a staff account, if the acting user may create that type. */
    UserResponseDto createStaff(StaffCreateRequestDto _staffCreateRequestDto, UserResponseDto _actingUser)
            throws ValidationException;

    /** Admin only: switch between staff types. Leaving EMPLOYEE clears the supervisor. */
    UserResponseDto changeStaffType(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException;

    /** Admin only: assign or clear an Employee's supervisor (must be a Sales Manager). */
    UserResponseDto changeSupervisor(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException;

    /** Deactivates or reactivates a staff member. */
    UserResponseDto changeActive(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException;

    /** Admin only (AdminFilter): changes any user's type, but never the acting user's own. */
    void changeUserType(UserTypeChangeRequestDto _userTypeChangeRequestDto, UserResponseDto _actingUser)
            throws ValidationException;
}
