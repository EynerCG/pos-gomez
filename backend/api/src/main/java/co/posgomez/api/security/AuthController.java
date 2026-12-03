package co.posgomez.api.security;

import co.posgomez.application.security.OrganizationService;
import co.posgomez.application.security.SessionService;
import co.posgomez.application.security.AuthenticationFailedException;
import co.posgomez.application.security.LoginThrottle;
import jakarta.servlet.http.HttpServletRequest;
import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import co.posgomez.domain.security.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

/**
 * Login, refresh and logout. The same in the cloud and on the station: the station validates against the
 * users it downloaded from the cloud, so it lets people sign in offline.
 */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final SessionService sessions;
    private final OrganizationService organization;
    private final LoginThrottle throttle;

    AuthController(SessionService sessions, OrganizationService organization, LoginThrottle throttle) {
        this.sessions = sessions;
        this.organization = organization;
        this.throttle = throttle;
    }

    /**
     * Not @Transactional: a failed login must store the attempt even though it answers 401. Too many failures
     * from the same address answer 429 before checking the password.
     */
    @PostMapping("/login")
    LoginResponse login(@Valid @RequestBody Credentials body, HttpServletRequest request) {
        String address = request.getRemoteAddr();
        throttle.check(address);
        try {
            return LoginResponse.of(sessions.login(body.username(), body.password()));
        } catch (AuthenticationFailedException e) {
            throttle.failed(address);
            throw e;
        }
    }

    @PostMapping("/refresh")
    @Transactional(noRollbackFor = RuntimeException.class)
    LoginResponse refresh(@Valid @RequestBody RefreshRequest body) {
        return LoginResponse.of(sessions.refresh(body.refreshToken()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void logout(@Valid @RequestBody RefreshRequest body) {
        sessions.logout(body.refreshToken());
    }

    @GetMapping("/me")
    Me me(Scope who) {
        return new Me(who.userId(), who.role(), who.branchId().orElse(null), who.allBranches());
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void changePassword(Scope who, @Valid @RequestBody PasswordChange body) {
        organization.changePassword(who, body.current(), body.next());
    }

    record Credentials(@NotBlank String username, @NotBlank String password) {
    }

    record RefreshRequest(@NotBlank String refreshToken) {
    }

    record PasswordChange(@NotBlank String current, @NotBlank String next) {
    }

    record Me(UUID userId, Role role, UUID branchId, boolean allBranches) {
    }

    record UserSummary(UUID id, String username, String name, Role role, UUID branchId) {
        static UserSummary of(User u) {
            return new UserSummary(u.id(), u.username(), u.name(), u.role(), u.branchId());
        }
    }

    record LoginResponse(String accessToken, Instant accessExpiresAt, String refreshToken, Instant refreshExpiresAt,
                         UserSummary user) {
        static LoginResponse of(SessionService.Login l) {
            return new LoginResponse(l.access().value(), l.access().expiresAt(), l.refreshToken(), l.refreshExpiresAt(),
                    UserSummary.of(l.user()));
        }
    }
}
