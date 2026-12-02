package co.joyeriapos.api.seguridad;

import co.joyeriapos.aplicacion.seguridad.Auditor;
import co.joyeriapos.aplicacion.seguridad.Puertos;
import co.joyeriapos.aplicacion.seguridad.ServicioOrganizacion;
import co.joyeriapos.aplicacion.seguridad.ServicioSesiones;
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
 * Seguridad común a la nube y a la caja (ADR-008):
 * <ul>
 *   <li>Contraseñas con Argon2.</li>
 *   <li>Token de acceso JWT firmado con HMAC-SHA256, de pocos minutos.</li>
 *   <li>Sin sesión en el servidor (stateless) y sin CSRF: el token va en la cabecera Authorization.</li>
 * </ul>
 */
@Configuration
public class SeguridadConfig {

    private static final Logger log = LoggerFactory.getLogger(SeguridadConfig.class);
    private static final SecureRandom AZAR = new SecureRandom();

    /** Rutas abiertas: ingreso, salud y documentación. Todo lo demás exige token. */
    static final String[] PUBLICAS = {
            "/api/auth/ingresar", "/api/auth/renovar", "/api/auth/salir",
            "/actuator/health", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"
    };

    @Bean
    @Order(10)
    SecurityFilterChain cadenaUsuarios(HttpSecurity http) throws Exception {
        return http
                .csrf(c -> c.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(PUBLICAS).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

    /**
     * Clave de firma de los JWT. En la nube se configura con POS_JWT_SECRETO (mínimo 32 caracteres).
     * Si falta, se genera una al azar: funciona, pero los tokens se invalidan al reiniciar.
     */
    @Bean
    SecretKey claveJwt(@Value("${pos.jwt.secreto:}") String secreto) {
        byte[] bytes;
        if (secreto == null || secreto.isBlank()) {
            log.warn("pos.jwt.secreto no está configurado: se usa una clave temporal y las sesiones se pierden al reiniciar");
            bytes = new byte[32];
            AZAR.nextBytes(bytes);
        } else {
            bytes = secreto.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) {
                throw new IllegalStateException("pos.jwt.secreto debe tener al menos 32 caracteres");
            }
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder codificadorJwt(SecretKey clave) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(clave));
    }

    @Bean
    JwtDecoder decodificadorJwt(SecretKey clave) {
        return NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    Puertos.EmisorTokens emisorTokens(JwtEncoder codificador, Clock reloj,
                                      @Value("${pos.jwt.duracion:PT15M}") Duration duracion) {
        return new EmisorTokensJwt(codificador, reloj, duracion);
    }

    /** Argon2id con los parámetros recomendados por Spring Security 5.8+ (16 MB, 2 iteraciones). */
    @Bean
    Puertos.CifradorContrasenas cifradorContrasenas() {
        Argon2PasswordEncoder argon2 = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        return new Puertos.CifradorContrasenas() {
            public String cifrar(String contrasena) {
                return argon2.encode(contrasena);
            }

            public boolean coincide(String contrasena, String hash) {
                return argon2.matches(contrasena, hash);
            }
        };
    }

    @Bean
    Auditor auditor(Puertos.AuditoriaRepositorio repositorio, Clock reloj) {
        return new Auditor(repositorio, reloj);
    }

    @Bean
    ServicioSesiones servicioSesiones(Puertos.UsuarioRepositorio usuarios, Puertos.SesionRepositorio sesiones,
                                      Puertos.CifradorContrasenas cifrador, Puertos.EmisorTokens emisor, Clock reloj) {
        return new ServicioSesiones(usuarios, sesiones, cifrador, emisor, reloj);
    }

    @Bean
    ServicioOrganizacion servicioOrganizacion(Puertos.SedeRepositorio sedes, Puertos.UsuarioRepositorio usuarios,
                                              Puertos.DispositivoRepositorio dispositivos,
                                              Puertos.SesionRepositorio sesiones, Puertos.CifradorContrasenas cifrador,
                                              Auditor auditor, Clock reloj) {
        return new ServicioOrganizacion(sedes, usuarios, dispositivos, sesiones, cifrador, auditor, reloj);
    }
}
