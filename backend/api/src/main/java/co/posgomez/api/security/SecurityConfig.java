package co.posgomez.api.security;

import co.posgomez.application.security.AuditLog;
import co.posgomez.application.security.OrganizationService;
import co.posgomez.application.security.SecurityPorts;
import co.posgomez.application.security.SessionService;
import co.posgomez.application.security.LoginThrottle;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;

/**
 * Security shared by the cloud and the station (ADR-008):
 * <ul>
 *   <li>Passwords hashed with Argon2.</li>
 *   <li>JWT access token signed with HMAC-SHA256, valid for a few minutes.</li>
 *   <li>Stateless, no CSRF: the token travels in the Authorization header.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Open routes: login, health and docs. Everything else requires a token. */
    static final String[] PUBLIC_PATHS = {
            "/", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout",
            "/actuator/health", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"
    };

    @Bean
    @Order(10)
    SecurityFilterChain userChain(HttpSecurity http) throws Exception {
        return http
                .csrf(c -> c.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

    /**
     * JWT signing key. In the cloud it is set with POS_JWT_SECRET (at least 32 characters).
     * When missing, a random one is generated: it works, but tokens become invalid after a restart.
     */
    @Bean
    SecretKey jwtKey(@Value("${pos.jwt.secret:}") String secret) {
        byte[] bytes;
        if (secret == null || secret.isBlank()) {
            log.warn("pos.jwt.secret is not set: using a temporary key, sessions are lost on restart");
            bytes = new byte[32];
            RANDOM.nextBytes(bytes);
        } else {
            bytes = secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) {
                throw new IllegalStateException("pos.jwt.secret must have at least 32 characters");
            }
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey key) {
        return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    SecurityPorts.TokenIssuer tokenIssuer(JwtEncoder encoder, Clock clock,
                                          @Value("${pos.jwt.duration:PT15M}") Duration duration) {
        return new JwtTokenIssuer(encoder, clock, duration);
    }

    /** Argon2id with the parameters recommended by Spring Security 5.8+ (16 MB, 2 iterations). */
    @Bean
    SecurityPorts.PasswordHasher passwordHasher() {
        Argon2PasswordEncoder argon2 = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        return new SecurityPorts.PasswordHasher() {
            public String hash(String password) {
                return argon2.encode(password);
            }

            public boolean matches(String password, String hash) {
                return argon2.matches(password, hash);
            }
        };
    }

    @Bean
    AuditLog auditLog(SecurityPorts.AuditRepository repository, Clock clock) {
        return new AuditLog(repository, clock);
    }

    @Bean
    SessionService sessionService(SecurityPorts.UserRepository users, SecurityPorts.SessionRepository sessions,
                                  SecurityPorts.PasswordHasher hasher, SecurityPorts.TokenIssuer issuer, Clock clock) {
        return new SessionService(users, sessions, hasher, issuer, clock);
    }

    @Bean
    LoginThrottle loginThrottle(Clock clock) {
        return new LoginThrottle(clock);
    }

    @Bean
    OrganizationService organizationService(SecurityPorts.BranchRepository branches, SecurityPorts.UserRepository users,
                                            SecurityPorts.StationRepository stations,
                                            SecurityPorts.SessionRepository sessions,
                                            SecurityPorts.PasswordHasher hasher, AuditLog audit, Clock clock) {
        return new OrganizationService(branches, users, stations, sessions, hasher, audit, clock);
    }
}
