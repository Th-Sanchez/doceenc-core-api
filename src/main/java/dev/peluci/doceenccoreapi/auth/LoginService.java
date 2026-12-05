package dev.peluci.doceenccoreapi.auth;

import dev.peluci.doceenccoreapi.shared.error.ApiException;
import dev.peluci.doceenccoreapi.shared.error.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginService {

    private static final Logger log = LoggerFactory.getLogger(LoginService.class);

    private final AuthenticationManager authenticationManager;
    private final LoginThrottle throttle;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public LoginService(AuthenticationManager authenticationManager, LoginThrottle throttle,
                        UserRepository users, PasswordEncoder passwordEncoder) {
        this.authenticationManager = authenticationManager;
        this.throttle = throttle;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    Authentication authenticate(String rawEmail, String password, String clientIp) {
        String email = User.normalizeEmail(rawEmail);

        throttle.assertNotLocked(email, clientIp);

        if (!PasswordPolicy.isWithinByteLimit(password)) {
            throttle.recordFailure(email, clientIp);
            throw invalidCredentials();
        }

        try {
            Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, password));
            throttle.recordSuccess(email, clientIp);
            log.info("audit.event=auth.login email={}", LoginThrottle.mask(email));
            return authentication;
        } catch (BadCredentialsException ex) {
            throttle.recordFailure(email, clientIp);
            throw invalidCredentials();
        } catch (InternalAuthenticationServiceException ex) {
            throw new IllegalStateException("Authentication could not be performed", ex);
        } catch (AuthenticationException ex) {
            throw invalidCredentials();
        }
    }

    @Transactional
    public void changePassword(String rawEmail, String currentPassword, String newPassword) {
        String email = User.normalizeEmail(rawEmail);
        if (!PasswordPolicy.isValidNewPassword(newPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED,
                    "Password must have between " + PasswordPolicy.MIN_LENGTH + " characters and "
                            + PasswordPolicy.MAX_BYTES + " UTF-8 bytes.");
        }

        User user = users.findByEmail(email).orElseThrow(LoginService::invalidCredentials);
        if (!PasswordPolicy.isWithinByteLimit(currentPassword)
                || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw invalidCredentials();
        }

        user.changePassword(passwordEncoder.encode(newPassword));
        users.saveAndFlush(user);
        log.info("audit.event=auth.password_changed email={}", LoginThrottle.mask(email));
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS,
                "Invalid email or password.");
    }
}
