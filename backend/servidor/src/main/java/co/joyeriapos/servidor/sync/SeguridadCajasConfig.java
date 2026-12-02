package co.joyeriapos.servidor.sync;

import co.joyeriapos.aplicacion.seguridad.AutenticacionFallidaException;
import co.joyeriapos.aplicacion.seguridad.ServicioOrganizacion;
import co.joyeriapos.dominio.seguridad.Dispositivo;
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
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Las rutas /api/sync/** no las usa una persona sino una caja. Cada caja se identifica con las cabeceras
 * X-Caja-Id y X-Caja-Secreto que recibió al registrarla. Una caja revocada recibe 401 y deja de sincronizar.
 */
@Configuration
class SeguridadCajasConfig {

    static final String CABECERA_ID = "X-Caja-Id";
    static final String CABECERA_SECRETO = "X-Caja-Secreto";
    static final String ATRIBUTO_CAJA = "pos.caja";

    @Bean
    @Order(5)
    SecurityFilterChain cadenaCajas(HttpSecurity http, ServicioOrganizacion organizacion,
                                    TransactionTemplate transaccion) throws Exception {
        return http
                .securityMatcher("/api/sync/**")
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new FiltroCaja(organizacion, transaccion), AbstractPreAuthenticatedProcessingFilter.class)
                .authorizeHttpRequests(a -> a.anyRequest().hasRole("CAJA"))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

    static final class FiltroCaja extends OncePerRequestFilter {

        private final ServicioOrganizacion organizacion;
        private final TransactionTemplate transaccion;

        FiltroCaja(ServicioOrganizacion organizacion, TransactionTemplate transaccion) {
            this.organizacion = organizacion;
            this.transaccion = transaccion;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta, FilterChain cadena)
                throws ServletException, IOException {
            String id = peticion.getHeader(CABECERA_ID);
            String secreto = peticion.getHeader(CABECERA_SECRETO);
            if (id != null && secreto != null) {
                try {
                    UUID cajaId = UUID.fromString(id);
                    Dispositivo caja = transaccion.execute(t -> organizacion.autenticarCaja(cajaId, secreto));
                    peticion.setAttribute(ATRIBUTO_CAJA, caja);
                    SecurityContextHolder.getContext().setAuthentication(new PreAuthenticatedAuthenticationToken(
                            caja.id(), null, AuthorityUtils.createAuthorityList("ROLE_CAJA")));
                } catch (AutenticacionFallidaException | IllegalArgumentException e) {
                    SecurityContextHolder.clearContext();
                }
            }
            cadena.doFilter(peticion, respuesta);
        }
    }
}
