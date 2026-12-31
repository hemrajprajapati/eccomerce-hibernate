package com.ecommerce.dto.auth;

import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.models.auth.User;

/**
 * What UserService needs to sign a user in: the password hash and the linked Facebook / Google IDs.
 * Only for the DAO, repository and service: never put it in the session or a response, use {@link #getUser()}.
 */
public final class UserCredentialsDto {

    private final UserResponseDto userResponseDto;
    private final String passwordHash;
    private final AuthProvider authProvider;
    private final String facebookId;
    private final String googleId;

    private UserCredentialsDto(User _user) {
        this.userResponseDto = UserResponseDto.fromEntity(_user);
        this.passwordHash = _user.getPasswordHash();
        this.authProvider = _user.getAuthProvider();
        this.facebookId = _user.getFacebookId();
        this.googleId = _user.getGoogleId();
    }

    public static UserCredentialsDto fromEntity(User _user) {
        return new UserCredentialsDto(_user);
    }

    /** The user without any credentials, safe to pass on. */
    public UserResponseDto getUser() { return userResponseDto; }
    /** BCrypt hash; null if the account only signs in with Facebook or Google. */
    public String getPasswordHash() { return passwordHash; }
    public boolean hasPassword() { return passwordHash != null && !passwordHash.isEmpty(); }
    public AuthProvider getAuthProvider() { return authProvider; }

    /** The linked ID for a social provider (null for LOCAL or when not linked). */
    public String getSocialId(AuthProvider _authProvider) {
        return switch (_authProvider) {
            case FACEBOOK -> facebookId;
            case GOOGLE -> googleId;
            case LOCAL -> null;
        };
    }
}
