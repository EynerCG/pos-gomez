package co.posgomez.api.security;

import co.posgomez.domain.security.Role;
import co.posgomez.domain.security.Scope;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Lets a controller declare {@code Scope who} as a parameter: it is built from the request's JWT
 * (user, role and branch). This way no controller forgets to filter by branch.
 */
@Configuration
public class ScopeResolver implements HandlerMethodArgumentResolver, WebMvcConfigurer {

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(this);
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(Scope.class);
    }

    @Override
    public Scope resolveArgument(MethodParameter parameter, ModelAndViewContainer mav, NativeWebRequest request,
                                 WebDataBinderFactory binder) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw new InsufficientAuthenticationException("A user is required");
        }
        return scopeOf(jwt);
    }

    /** A token without user or role is invalid: the answer is 401, never an internal error. */
    static Scope scopeOf(Jwt jwt) {
        String user = jwt.getSubject();
        String role = jwt.getClaimAsString(JwtTokenIssuer.ROLE);
        if (user == null || role == null) {
            throw new InsufficientAuthenticationException("Token without user or role");
        }
        String branch = jwt.getClaimAsString(JwtTokenIssuer.BRANCH);
        return new Scope(UUID.fromString(user), Role.valueOf(role), Optional.ofNullable(branch).map(UUID::fromString));
    }
}
