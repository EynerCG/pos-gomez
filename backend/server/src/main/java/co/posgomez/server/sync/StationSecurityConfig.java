package co.posgomez.server.sync;

import co.posgomez.application.security.AuthenticationFailedException;
import co.posgomez.application.security.OrganizationService;
import co.posgomez.domain.security.Station;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * The /api/sync/** routes are used by a station, not by a person. Each station identifies itself with the
 * X-Station-Id and X-Station-Secret headers it received when registered. A revoked station gets 401 and stops
 * syncing.
 */
@Configuration
class StationSecurityConfig {

    static final String ID_HEADER = "X-Station-Id";
    static final String SECRET_HEADER = "X-Station-Secret";
    static final String STATION_ATTRIBUTE = "pos.station";

    @Bean
    @Order(5)
    SecurityFilterChain stationChain(HttpSecurity http, OrganizationService organization,
                                     TransactionTemplate transaction) throws Exception {
        return http
                .securityMatcher("/api/sync/**")
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new StationFilter(organization, transaction),
                        AbstractPreAuthenticatedProcessingFilter.class)
                .authorizeHttpRequests(a -> a.anyRequest().hasRole("STATION"))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

    static final class StationFilter extends OncePerRequestFilter {

        private final OrganizationService organization;
        private final TransactionTemplate transaction;

        StationFilter(OrganizationService organization, TransactionTemplate transaction) {
            this.organization = organization;
            this.transaction = transaction;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String id = request.getHeader(ID_HEADER);
            String secret = request.getHeader(SECRET_HEADER);
            if (id != null && secret != null) {
                try {
                    UUID stationId = UUID.fromString(id);
                    Station station = transaction.execute(t -> organization.authenticateStation(stationId, secret));
                    request.setAttribute(STATION_ATTRIBUTE, station);
                    SecurityContextHolder.getContext().setAuthentication(new PreAuthenticatedAuthenticationToken(
                            station.id(), null, AuthorityUtils.createAuthorityList("ROLE_STATION")));
                } catch (AuthenticationFailedException | IllegalArgumentException e) {
                    SecurityContextHolder.clearContext();
                }
            }
            chain.doFilter(request, response);
        }
    }
}
