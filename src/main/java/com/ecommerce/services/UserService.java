package com.ecommerce.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.regex.Pattern;

import org.mindrot.jbcrypt.BCrypt;

import com.ecommerce.dto.auth.ForgotPasswordRequestDto;
import com.ecommerce.dto.auth.LoginRequestDto;
import com.ecommerce.dto.auth.OtpRequestDto;
import com.ecommerce.dto.auth.PasswordResetRequestDto;
import com.ecommerce.dto.auth.RegisterRequestDto;
import com.ecommerce.dto.auth.StaffCreateRequestDto;
import com.ecommerce.dto.auth.StaffPageResponseDto;
import com.ecommerce.dto.auth.StaffUpdateRequestDto;
import com.ecommerce.dto.auth.UserCredentialsDto;
import com.ecommerce.dto.auth.UserReportRowResponseDto;
import com.ecommerce.dto.auth.UserReportTotalsResponseDto;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.auth.UserTypeChangeRequestDto;
import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.models.auth.Permission;
import com.ecommerce.models.auth.User;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.models.order.DeliveryAddress;
import com.ecommerce.repositories.UserRepository;
import com.ecommerce.repositories.interfaces.UserRepositoryInterface;
import com.ecommerce.services.serviceInterfaces.UserServiceInterface;
import com.ecommerce.util.OAuthProfile;
import com.ecommerce.util.ParallelQueries;
import com.ecommerce.util.Transactions;

/** {@link UserServiceInterface} using the repositories. */
public class UserService implements UserServiceInterface {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE = Pattern.compile("[6-9]\\d{9}");
    private static final String NOT_ALLOWED = "You are not allowed to make that change.";

    private static final int TIMEOUT_SECONDS = 3;

    private final UserRepositoryInterface userRepository;
    private final ExecutorService executor;

    public UserService() {
        this(new UserRepository(), ParallelQueries.executor());
    }

    public UserService(UserRepositoryInterface userRepository, ExecutorService executor) {
        this.userRepository = userRepository;
        this.executor = executor;
    }

    // ---------------- finding ----------------

    @Override
    public Optional<UserResponseDto> findActiveById(long id) {
        return userRepository.findById(id).filter(UserResponseDto::isActive);
    }

    @Override
    public String findVerifiedPhone(long userId) {
        return userRepository.findVerifiedPhone(userId).orElse(null);
    }

    @Override
    public StaffPageResponseDto findStaffPage(UserResponseDto _user) {
        if (!_user.can(Permission.MANAGE_STAFF)) {
            return new StaffPageResponseDto(userRepository.findBySupervisor(_user.getId()), List.of());
        }
        CompletableFuture<List<UserResponseDto>> staffFuture = CompletableFuture.supplyAsync(
                userRepository::findStaff, executor);
        CompletableFuture<List<UserResponseDto>> salesManagersFuture = CompletableFuture.supplyAsync(
                () -> userRepository.findByUserType(UserType.SALES_MANAGER), executor);

        ParallelQueries.awaitAll(TIMEOUT_SECONDS, staffFuture, salesManagersFuture);

        return new StaffPageResponseDto(staffFuture.join(), salesManagersFuture.join());
    }

    // ---------------- reports ----------------

    @Override
    public List<UserResponseDto> findRecent(int limit) {
        return userRepository.findRecent(limit);
    }

    @Override
    public List<UserReportRowResponseDto> findForReport(String search, UserType userType, LocalDateTime from,
                                                        LocalDateTime to) {
        return userRepository.findForReport(search, userType, from, to);
    }

    @Override
    public UserReportTotalsResponseDto calculateReportTotals(List<UserReportRowResponseDto> rows) {
        long adminCount = 0;
        long staffCount = 0;
        long endUserCount = 0;
        long buyerCount = 0;
        BigDecimal totalSpent = BigDecimal.ZERO;
        for (UserReportRowResponseDto _userReportRow : rows) {
            if (_userReportRow.getUserType() == UserType.ADMIN) {
                adminCount++;
            } else if (_userReportRow.getUserType().isStaff()) {
                staffCount++;
            } else {
                endUserCount++;
            }
            if (_userReportRow.getOrderCount() > 0) {
                buyerCount++;
            }
            totalSpent = totalSpent.add(_userReportRow.getTotalSpent());
        }
        return new UserReportTotalsResponseDto(adminCount, staffCount, endUserCount, buyerCount, totalSpent);
    }

    @Override
    public long countByUserType(UserType type) {
        return userRepository.countByUserType(type);
    }

    @Override
    public long countStaff() {
        return userRepository.countStaff();
    }

    @Override
    public long countRegisteredSince(LocalDateTime since) {
        return userRepository.countRegisteredSince(since);
    }

    // ---------------- signing up and in ----------------

    @Override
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
        return userRepository.save(_user);
    }

    @Override
    public UserResponseDto login(LoginRequestDto _loginRequestDto) throws ValidationException {
        if (_loginRequestDto.email().isEmpty() || _loginRequestDto.password().isEmpty()) {
            throw new ValidationException("Email and password are required.");
        }
        UserCredentialsDto _userCredentialsDto =
                userRepository.findCredentialsByEmail(_loginRequestDto.email()).orElse(null);
        if (_userCredentialsDto != null && !_userCredentialsDto.hasPassword()) {
            String via = _userCredentialsDto.getAuthProvider().getLabel();
            throw new ValidationException("This account signs in with " + via
                    + ". Please use \"Continue with " + via + "\".");
        }
        if (_userCredentialsDto == null
                || !BCrypt.checkpw(_loginRequestDto.password(), _userCredentialsDto.getPasswordHash())) {
            throw new ValidationException("Invalid email or password.");
        }
        return requireActive(_userCredentialsDto.getUser());
    }

    @Override
    public UserResponseDto loginWithSocial(OAuthProfile profile) throws ValidationException {
        AuthProvider provider = profile.provider();
        Optional<UserResponseDto> linked = userRepository.findBySocialId(provider, profile.id());
        if (linked.isPresent()) {
            return requireActive(linked.get());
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

        Optional<UserCredentialsDto> byEmail = userRepository.findCredentialsByEmail(email);
        if (byEmail.isPresent()) {
            UserCredentialsDto _userCredentialsDto = byEmail.get();
            UserResponseDto existing = _userCredentialsDto.getUser();
            if (existing.isBackOffice()) {
                // Never let a social account take over an admin or staff account by email alone.
                throw new ValidationException("Staff and administrator accounts must sign in with email and password.");
            }
            if (_userCredentialsDto.getSocialId(provider) != null) {
                throw new ValidationException("This email is already linked to a different " + provider.getLabel()
                        + " account.");
            }
            userRepository.updateSocialId(existing.getId(), provider, profile.id());
            return requireActive(existing);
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
        return userRepository.save(_user);
    }

    // ---------------- password reset, verified phone ----------------

    @Override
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

    @Override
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

    @Override
    public String validPhone(OtpRequestDto _otpRequestDto) throws ValidationException {
        String phone = DeliveryAddress.normalize(_otpRequestDto.phone());
        if (!PHONE.matcher(phone).matches()) {
            throw new ValidationException("Enter a valid 10-digit mobile number first.");
        }
        return phone;
    }

    @Override
    public void setVerifiedPhone(long userId, String phone) {
        userRepository.updateVerifiedPhone(userId, phone);
    }

    // ---------------- staff and admin accounts ----------------

    @Override
    public AdminSetup ensureAdmin(String email, String password, String fullName) {
        String normalizedEmail = email.trim().toLowerCase();
        Optional<UserResponseDto> existing = userRepository.findByEmail(normalizedEmail);
        if (existing.isPresent()) {
            if (existing.get().isAdmin()) {
                return AdminSetup.ALREADY_ADMIN;
            }
            updateUserType(existing.get().getId(), UserType.ADMIN);
            return AdminSetup.PROMOTED;
        }
        if (password == null || password.length() < 6) {
            return AdminSetup.PASSWORD_TOO_SHORT;
        }
        createBackOfficeUser(fullName, normalizedEmail, password, UserType.ADMIN, null);
        return AdminSetup.CREATED;
    }

    private UserResponseDto createBackOfficeUser(String fullName, String email, String password, UserType type,
                                                 Long supervisorId) {
        User _newUser = new User(fullName, email, hash(password));
        _newUser.setUserType(type);
        long userId = Transactions.run(() -> {
            if (supervisorId != null) {
                _newUser.setSupervisor(userRepository.getReference(supervisorId));
            }
            return userRepository.save(_newUser).getId();
        });
        return reload(userId); // with the supervisor's name
    }

    @Override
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
        Long supervisorId = null;
        if (type == UserType.EMPLOYEE) {
            if (!_actingUser.isAdmin()) {
                supervisorId = _actingUser.getId();
            } else if (_staffCreateRequestDto.supervisorId() != null) {
                supervisorId = findSalesManager(_staffCreateRequestDto.supervisorId()).orElseThrow(
                        () -> new ValidationException("Please choose a valid Sales Manager as supervisor.")).getId();
            }
        }
        return createBackOfficeUser(fullName, email, password, type, supervisorId);
    }

    @Override
    public UserResponseDto changeStaffType(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException {
        UserResponseDto _staffMember = editableStaff(_staffUpdateRequestDto, _actingUser);
        UserType type = _staffUpdateRequestDto.userType();
        if (type == null || !type.isStaff() || !_actingUser.can(Permission.MANAGE_STAFF)) {
            throw new ValidationException(NOT_ALLOWED);
        }
        updateUserType(_staffMember.getId(), type);
        return reload(_staffMember.getId());
    }

    @Override
    public UserResponseDto changeSupervisor(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException {
        UserResponseDto _staffMember = editableStaff(_staffUpdateRequestDto, _actingUser);
        if (!_actingUser.can(Permission.MANAGE_STAFF) || _staffMember.getUserType() != UserType.EMPLOYEE) {
            throw new ValidationException(NOT_ALLOWED);
        }
        Long supervisorId = _staffUpdateRequestDto.supervisorId();
        if (supervisorId != null && findSalesManager(supervisorId).isEmpty()) {
            throw new ValidationException(NOT_ALLOWED);
        }
        userRepository.updateSupervisor(_staffMember.getId(), supervisorId);
        return reload(_staffMember.getId());
    }

    @Override
    public UserResponseDto changeActive(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException {
        UserResponseDto _staffMember = editableStaff(_staffUpdateRequestDto, _actingUser);
        if (_staffUpdateRequestDto.active() == null) {
            throw new ValidationException("Say whether the account should be active.");
        }
        userRepository.updateActive(_staffMember.getId(), _staffUpdateRequestDto.active());
        return reload(_staffMember.getId());
    }

    @Override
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
    private UserResponseDto editableStaff(StaffUpdateRequestDto _staffUpdateRequestDto, UserResponseDto _actingUser)
            throws ValidationException {
        Long userId = _staffUpdateRequestDto.userId();
        if (userId == null || userId.equals(_actingUser.getId())) {
            throw new ValidationException(NOT_ALLOWED);
        }
        UserResponseDto _staffMember = userRepository.findById(userId).orElse(null);
        if (_staffMember == null || !_staffMember.getUserType().isStaff()) {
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
    private Optional<UserResponseDto> findSalesManager(long id) {
        return userRepository.findById(id).filter(_user -> _user.getUserType() == UserType.SALES_MANAGER);
    }

    private static UserResponseDto requireActive(UserResponseDto _user) throws AccountDisabledException {
        if (!_user.isActive()) {
            throw new AccountDisabledException();
        }
        return _user;
    }

    /** The user as stored now, after a change. */
    private UserResponseDto reload(long userId) {
        return userRepository.findById(userId).orElseThrow();
    }

    private static String hash(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt());
    }
}
