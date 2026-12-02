package co.posgomez.api.security;

import co.posgomez.application.security.SecurityPorts;
import co.posgomez.domain.security.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Issues the access JWT with what is needed to build the {@code Scope}: user, role and branch. */
class JwtTokenIssuer implements SecurityPorts.TokenIssuer {

    static final String ISSUER = "pos-gomez";
    static final String ROLE = "role";
    static final String BRANCH = "branch";

    private final JwtEncoder encoder;
    private final Clock clock;
    private final Duration duration;

    JwtTokenIssuer(JwtEncoder encoder, Clock clock, Duration duration) {
        this.encoder = encoder;
        this.clock = clock;
        this.duration = duration;
    }

    @Override
    public SecurityPorts.AccessToken issue(User user) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(duration);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.id().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim("name", user.name())
                .claim(ROLE, user.role().name());
        if (user.branchId() != null) {
            claims.claim(BRANCH, user.branchId().toString());
        }
        String value = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();
        return new SecurityPorts.AccessToken(value, expiresAt);
    }
}
