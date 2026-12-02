package co.joyeriapos.api.seguridad;

import co.joyeriapos.dominio.seguridad.Alcance;
import co.joyeriapos.dominio.seguridad.Rol;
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
 * Permite declarar {@code Alcance quien} como parámetro de un controlador: se arma con el JWT
 * de la petición (usuario, rol y sede). Así ningún controlador olvida filtrar por sede.
 */
@Configuration
public class AlcanceResolver implements HandlerMethodArgumentResolver, WebMvcConfigurer {

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(this);
    }

    @Override
    public boolean supportsParameter(MethodParameter parametro) {
        return parametro.getParameterType().equals(Alcance.class);
    }

    @Override
    public Alcance resolveArgument(MethodParameter parametro, ModelAndViewContainer mav, NativeWebRequest peticion,
                                   WebDataBinderFactory binder) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw new InsufficientAuthenticationException("Se requiere un usuario");
        }
        return alcanceDe(jwt);
    }

    /** Un token sin usuario o sin rol es inválido: se responde 401, nunca un error interno. */
    static Alcance alcanceDe(Jwt jwt) {
        String usuario = jwt.getSubject();
        String rol = jwt.getClaimAsString(EmisorTokensJwt.ROL);
        if (usuario == null || rol == null) {
            throw new InsufficientAuthenticationException("Token sin usuario o sin rol");
        }
        String sede = jwt.getClaimAsString(EmisorTokensJwt.SEDE);
        return new Alcance(UUID.fromString(usuario), Rol.valueOf(rol), Optional.ofNullable(sede).map(UUID::fromString));
    }
}
