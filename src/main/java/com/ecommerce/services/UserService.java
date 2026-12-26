package com.ecommerce.services;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import org.mindrot.jbcrypt.BCrypt;

import com.ecommerce.dto.auth.ForgotPasswordRequestDto;
import com.ecommerce.dto.auth.LoginRequestDto;
import com.ecommerce.dto.auth.OtpRequestDto;
import com.ecommerce.dto.auth.PasswordResetRequestDto;
import com.ecommerce.dto.auth.RegisterRequestDto;
import com.ecommerce.dto.auth.StaffCreateRequestDto;
import com.ecommerce.dto.auth.StaffUpdateRequestDto;
import com.ecommerce.dto.auth.UserReportRowResponseDto;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.auth.UserTypeChangeRequestDto;
import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.models.auth.Permission;
import com.ecommerce.models.auth.User;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.models.order.DeliveryAddress;
import com.ecommerce.repositories.UserRepositoryImpl;
import com.ecommerce.repositories.interfaces.UserRepository;
import com.ecommerce.util.OAuthProfile;
import com.ecommerce.util.Transactions;

/**
 * Customer, staff and admin accounts. Takes request DTOs, checks them, and answers with UserResponseDto:
 * the User entity never leaves this class. Passwords are hashed here and never stored as typed.
 */
public class UserService {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE = Pattern.compile("[6-9]\\d{9}");
    private static final String NOT_ALLOWED = "You are not allowed to make that change.";

    private final UserRepository userRepository = new UserRepositoryImpl();

    // ---------------- finding ----------------

    public Optional<UserResponseDto> findById(long id) {
        return userRepository.findById(id).map(UserResponseDto::fromEntity);
    }

    public Optional<UserResponseDto> findByEmail(String email) {
        return userRepository.findByEmail(email).map(UserResponseDto::fromEntity);
    }

    /** The mobile number this user proved they own, or null. */
    public String findVerifiedPhone(long userId) {
        return userRepository.findById(userId).map(User::getVerifiedPhone).orElse(null);
    }

    public List<UserResponseDto> findSalesManagers() {
        return toResponseDtos(userRepository.findByUserType(UserType.SALES_MANAGER));
    }

    public List<UserResponseDto> findStaff() {
        return toResponseDtos(userRepository.findStaff());
    }

    /** Staff supervised by this user (a Sales Manager's team). */
    public List<UserResponseDto> findTeam(long supervisorId) {
        return toResponseDtos(userRepository.findBySupervisor(supervisorId));
    }

    // ---------------- reports ----------------

    public List<UserResponseDto> findRecent(int limit) {
        return toResponseDtos(userRepository.findRecent(limit));
    }

    public List<UserReportRowResponseDto> findForReport(String search, UserType userType, LocalDateTime from,
                                                        LocalDateTime to) {
        return userRepository.findForReport(search, userType, from, to).stream()
                .map(UserReportRowResponseDto::fromEntity).toList();
    }

    public long countByUserType(UserType type) {
        return userRepository.countByUserType(type);
    }

    public long countStaff() {
        return userRepository.countStaff();
    }

    public long countRegisteredSince(LocalDateTime since) {
        return userRepository.countRegisteredSince(since);
    }

    // ---------------- signing up and in ----------------

    /** Creates a customer account that signs in with email and password. */
    public UserResponseDto register(RegisterRequestDto _registerRequestDto) throws ValidationException {
        String email = _registerRequestDto.email();
        String password = _registerRequestDto.password();
        if (_registerRequestDto.fullName().isEmpty() || email.isEmpty() || password.isEmpty()) {
            throw new ValidationException("All fields are required.");
        }
        if (_registerRequestDto.fullName().length() > 100) {
            throw new ValidationException("Name must be 100 characters or fewer.");
        }
        if (!EMAIL.matcher(email).matches()) {
            throw new ValidationException("Please enter a valid email address.");
        }
        if (password.length() < 6) {
            throw new ValidationException("Password must be at least 6 characters.");
        }
        if (!password.equals(_registerRequestDto.confirmPassword())) {
            throw new ValidationException("Passwords do not match.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ValidationException("An account with this email already exists.");
        }
        User _user = new User(_registerRequestDto.fullName(), email, hash(password));
        userRepository.save(_user);
        return UserResponseDto.fromEntity(_user);
    }

    /** The account with this email and password. The caller must still check that it is active. */
    public UserResponseDto login(LoginRequestDto _loginRequestDto) throws ValidationException {
        if (_loginRequestDto.email().isEmpty() || _loginRequestDto.password().isEmpty()) {
            throw new ValidationException("Email and password are required.");
        }
        User _user = userRepository.findByEmail(_loginRequestDto.email()).orElse(null);
        if (_user != null && !_user.hasPassword()) {
            String via = _user.getAuthProvider().getLabel();
            throw new ValidationException("This account signs in with " + via
                    + ". Please use \"Continue with " + via + "\".");
        }
        if (_user == null || !BCrypt.checkpw(_loginRequestDto.password(), _user.getPasswordHash())) {
            throw new ValidationException("Invalid email or password.");
        }
        return UserResponseDto.fromEntity(_user);
    }

    /**
     * Finds the local account for a Facebook or Google identity:
     * 1. an account already linked to this provider ID;
     * 2. otherwise an account with the same (verified) email, which gets linked;
     * 3. otherwise a new END_USER account without a password.
     * Admin and staff accounts are never linked by email alone.
     */
    public UserResponseDto loginWithSocial(OAuthProfile profile) throws ValidationException {
        AuthProvider provider = profile.provider();
        Optional<User> linked = userRepository.findBySocialId(provider, profile.id());
        if (linked.isPresent()) {
            return UserResponseDto.fromEntity(linked.get());
        }

        if (profile.email() == null) {
            throw new ValidationException("Your " + provider.getLabel() + " account didn't share an email address. "
                    + "Please allow email access, or register with email and password.");
        }
        if (!profile.emailVerified()) {
            throw new ValidationException("Your " + provider.getLabel() + " email address isn't verified. "
                    + "Please verify it with " + provider.getLabel() + " first, or register with email and password.");
        }
        String email = profile.email().trim().toLowerCase();

        Optional<User> byEmail = userRepository.findByEmail(email);
        if (byEmail.isPresent()) {
            User existing = byEmail.get();
            if (existing.isBackOffice()) {
                // Never let a social account take over an admin or staff account by email alone.
                throw new ValidationException("Staff and administrator accounts must sign in with email and password.");
            }
            if (existing.getSocialId(provider) != null) {
                throw new ValidationException("This email is already linked to a different " + provider.getLabel()
                        + " account.");
            }
            userRepository.updateSocialId(existing.getId(), provider, profile.id());
            return UserResponseDto.fromEntity(existing);
        }

        String name;
        if (profile.name() == null || profile.name().isBlank()) {
            name = provider.getLabel() + " User";
        } else {
            name = profile.name().trim();
        }
        if (name.length() > 100) {
            name = name.substring(0, 100);
        }
        User _user = new User(name, email, null);
        _user.setAuthProvider(provider);
        _user.setSocialId(provider, profile.id());
        userRepository.save(_user);
        return UserResponseDto.fromEntity(_user);
    }

    // ---------------- password reset, verified phone ----------------

    /** Step 1 of a password reset: returns the email if an account has it. */
    public String verifyResetEmail(ForgotPasswordRequestDto _forgotPasswordRequestDto) throws ValidationException {
        String email = _forgotPasswordRequestDto.email();
        if (email.isEmpty()) {
            throw new ValidationException("Please enter your email address.");
        }
        if (!userRepository.existsByEmail(email)) {
            throw new ValidationException("No account is registered with this email.");
        }
        return email;
    }

    /** Step 2 of a password reset. verifiedEmail must come from step 1, never from the client. */
    public void resetPassword(String verifiedEmail, PasswordResetRequestDto _passwordResetRequestDto)
            throws ValidationException {
        String password = _passwordResetRequestDto.password();
        if (password.length() < 6) {
            throw new ValidationException("Password must be at least 6 characters.");
        }
        if (!password.equals(_passwordResetRequestDto.confirmPassword())) {
            throw new ValidationException("Passwords do not match.");
        }
        userRepository.updatePasswordHash(verifiedEmail, hash(password));
    }

    /** The request's mobile number as 10 digits. */
    public String validPhone(OtpRequestDto _otpRequestDto) throws ValidationException {
        String phone = DeliveryAddress.normalize(_otpRequestDto.phone());
        if (!PHONE.matcher(phone).matches()) {
            throw new ValidationException("Enter a valid 10-digit mobile number first.");
        }
        return phone;
    }

    /** Remembers a mobile number the user proved they own (OTP), so later checkouts skip the OTP. */
    public void setVerifiedPhone(long userId, String phone) {
        userRepository.updateVerifiedPhone(userId, phone);
    }

    // ---------------- staff and admin accounts ----------------

    /** Creates an account of any type without checking who asks: only for the admin created at startup. */
    public UserResponseDto createBackOfficeUser(String fullName, String email, String password, UserType type) {
        return createBackOfficeUser(fullName, email, password, type, null);
    }

    private UserResponseDto createBackOfficeUser(String fullName, String email, String password, UserType type,
                                                 User _supervisor) {
        User _user = new User(fullName, email, hash(password));
        _user.setUserType(type);
        _user.setSupervisor(_supervisor);
        userRepository.save(_user);
        return UserResponseDto.fromEntity(_user);
    }

    /** Creates a staff account, if the acting user may create that type. */
    public UserResponseDto createStaff(StaffCreateRequestDto _staffCreateRequestDto, UserResponseDto _actingUser)
            throws ValidationException {
        String fullName = _staffCreateRequestDto.fullName();
        String email = _staffCreateRequestDto.email();
        String password = _staffCreateRequestDto.password();
        UserType type = _staffCreateRequestDto.userType();
        if (fullName.isEmpty() || email.isEmpty() || password.isEmpty()) {
            throw new ValidationException("Name, email and temporary password are required.");
        }
        if (fullName.length() > 100) {
            throw new ValidationException("Name must be 100 characters or fewer.");
        }
        if (!EMAIL.matcher(email).matches()) {
            throw new ValidationException("Please enter a valid email address.");
        }
        if (type == null || !_actingUser.getUserType().creatableTypes().contains(type)) {
            if (_actingUser.isAdmin()) {
                throw new ValidationException("Please choose a staff user type.");
            } else {
                throw new ValidationException("You can only create Employees.");
            }
        }
        if (password.length() < 6) {
            throw new ValidationException("Temporary password must be at least 6 characters.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ValidationException("An account with this email already exists.");
        }

        // Supervisor: a Sales Manager always supervises the Employees they create;
        // an Admin may pick one for an Employee.
        User _supervisor = null;
        if (type == UserType.EMPLOYEE) {
            if (!_actingUser.isAdmin()) {
                _supervisor = userRepository.findById(_actingUser.getId()).orElseThrow();
            } else if (_staffCreateRequestDto.supervisorId() != null) {
                _supervisor = findSalesManager(_staffCreateRequestDto.supervisorId()).orElseThrow(
                        () -> new ValidationException("Please choose a valid Sales Manager as supervisor."));
            }
        }
        return createBackOfficeUser(fullName, email, password, type, _supervisor);
    }

    /** Admin only: switch between staff types. Leaving EMPLOYEE clears the supervisor. */
    public UserResponseDto changeStaffType(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException {
        User _staffMember = editableStaff(_staffUpdateRequestDto, _actingUser);
        UserType type = _staffUpdateRequestDto.userType();
        if (type == null || !type.isStaff() || !_actingUser.can(Permission.MANAGE_STAFF)) {
            throw new ValidationException(NOT_ALLOWED);
        }
        updateUserType(_staffMember.getId(), type);
        _staffMember.setUserType(type);
        if (type != UserType.EMPLOYEE) {
            _staffMember.setSupervisor(null);
        }
        return UserResponseDto.fromEntity(_staffMember);
    }

    /** Admin only: assign or clear an Employee's supervisor (must be a Sales Manager). */
    public UserResponseDto changeSupervisor(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException {
        User _staffMember = editableStaff(_staffUpdateRequestDto, _actingUser);
        if (!_actingUser.can(Permission.MANAGE_STAFF) || _staffMember.getUserType() != UserType.EMPLOYEE) {
            throw new ValidationException(NOT_ALLOWED);
        }
        Long supervisorId = _staffUpdateRequestDto.supervisorId();
        User _supervisor = null;
        if (supervisorId != null) {
            _supervisor = findSalesManager(supervisorId).orElseThrow(() -> new ValidationException(NOT_ALLOWED));
        }
        userRepository.updateSupervisor(_staffMember.getId(), supervisorId);
        _staffMember.setSupervisor(_supervisor);
        return UserResponseDto.fromEntity(_staffMember);
    }

    /** Deactivates or reactivates a staff member. */
    public UserResponseDto changeActive(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException {
        User _staffMember = editableStaff(_staffUpdateRequestDto, _actingUser);
        if (_staffUpdateRequestDto.active() == null) {
            throw new ValidationException("Say whether the account should be active.");
        }
        userRepository.updateActive(_staffMember.getId(), _staffUpdateRequestDto.active());
        _staffMember.setActive(_staffUpdateRequestDto.active());
        return UserResponseDto.fromEntity(_staffMember);
    }

    /** Admin only (AdminFilter): changes any user's type, but never the acting user's own. */
    public void changeUserType(UserTypeChangeRequestDto _userTypeChangeRequestDto, UserResponseDto _actingUser)
            throws ValidationException {
        if (_userTypeChangeRequestDto.userId() == null || _userTypeChangeRequestDto.newUserType() == null) {
            throw new ValidationException("Please choose a user and a valid user type.");
        }
        if (_userTypeChangeRequestDto.userId().equals(_actingUser.getId())) {
            throw new ValidationException("You cannot change your own user type.");
        }
        updateUserType(_userTypeChangeRequestDto.userId(), _userTypeChangeRequestDto.newUserType());
    }

    /** Makes an existing account an admin, without checking who asks: only for the admin set up at startup. */
    public void promoteToAdmin(long userId) {
        updateUserType(userId, UserType.ADMIN);
    }

    // ---------------- helpers ----------------

    /** Changes the user type. Only Employees have a supervisor, so any other type clears it. */
    private void updateUserType(long userId, UserType type) {
        Transactions.run(() -> {
            userRepository.updateUserType(userId, type);
            if (type != UserType.EMPLOYEE) {
                userRepository.updateSupervisor(userId, null);
            }
            return null;
        });
    }

    /**
     * The staff member named by userId, if the acting user may manage them:
     * Admin: any staff account. Sales Manager: only Employees they supervise. Never yourself.
     */
    private User editableStaff(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException {
        Long userId = _staffUpdateRequestDto.userId();
        if (userId == null || userId.equals(_actingUser.getId())) {
            throw new ValidationException(NOT_ALLOWED);
        }
        User _staffMember = userRepository.findById(userId).orElse(null);
        if (_staffMember == null || !_staffMember.isStaff()) {
            throw new ValidationException(NOT_ALLOWED);
        }
        boolean ownEmployee = _staffMember.getUserType() == UserType.EMPLOYEE
                && userRepository.findSupervisorId(userId).filter(_actingUser.getId()::equals).isPresent();
        if (!_actingUser.can(Permission.MANAGE_STAFF) && !ownEmployee) {
            throw new ValidationException(NOT_ALLOWED);
        }
        return _staffMember;
    }

    /** The user with this ID, only if they are a Sales Manager (the only type that can supervise). */
    private Optional<User> findSalesManager(long id) {
        return userRepository.findById(id).filter(_user -> _user.getUserType() == UserType.SALES_MANAGER);
    }

    private static List<UserResponseDto> toResponseDtos(List<User> users) {
        return users.stream().map(UserResponseDto::fromEntity).toList();
    }

    private static String hash(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt());
    }
}
