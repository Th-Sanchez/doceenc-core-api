package dev.peluci.doceenccoreapi.auth;

import dev.peluci.doceenccoreapi.auth.dto.ChangePasswordRequest;
import dev.peluci.doceenccoreapi.auth.dto.LoginRequest;
import dev.peluci.doceenccoreapi.auth.dto.MeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final LoginService loginService;
    private final SecurityContextRepository securityContextRepository;
    private final SecurityContextHolderStrategy securityContextHolderStrategy = SecurityContextHolder.getContextHolderStrategy();

    public AuthController(LoginService loginService, SecurityContextRepository securityContextRepository) {
        this.loginService = loginService;
        this.securityContextRepository = securityContextRepository;
    }

    @PostMapping("/login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "login", summary = "Log in and start a session (204 + SESSION cookie); 401 INVALID_CREDENTIALS on failure")
    @SecurityRequirements
    ResponseEntity<Void> login(@Valid @RequestBody LoginRequest body,
                               HttpServletRequest request, HttpServletResponse response) {
        Authentication authentication = loginService.authenticate(body.email(), body.password(), request.getRemoteAddr());

        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "logout", summary = "End the current session")
    ResponseEntity<Void> logout(Authentication authentication, HttpServletRequest request) {
        if (authentication != null && authentication.getName() != null) {
            log.info("audit.event=auth.logout email={}", LoginThrottle.mask(authentication.getName()));
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "changePassword", summary = "Change the authenticated user's password and rotate the session ID")
    ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest body,
                                        Authentication authentication, HttpServletRequest request) {
        loginService.changePassword(authentication.getName(), body.currentPassword(), body.newPassword());
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(operationId = "me", summary = "Return the authenticated user; 401 UNAUTHENTICATED when there is no valid session")
    MeResponse me(Authentication authentication) {
        return new MeResponse(authentication.getName());
    }
}
