package co.joyeriapos.api.seguridad;

import co.joyeriapos.aplicacion.seguridad.Puertos;
import co.joyeriapos.dominio.seguridad.Usuario;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Emite el JWT de acceso con lo necesario para armar el {@code Alcance}: usuario, rol y sede. */
class EmisorTokensJwt implements Puertos.EmisorTokens {

    static final String EMISOR = "pos-gomez";
    static final String ROL = "rol";
    static final String SEDE = "sede";

    private final JwtEncoder codificador;
    private final Clock reloj;
    private final Duration duracion;

    EmisorTokensJwt(JwtEncoder codificador, Clock reloj, Duration duracion) {
        this.codificador = codificador;
        this.reloj = reloj;
        this.duracion = duracion;
    }

    @Override
    public Puertos.TokenAcceso emitir(Usuario usuario) {
        Instant ahora = reloj.instant();
        Instant expira = ahora.plus(duracion);
        JwtClaimsSet.Builder datos = JwtClaimsSet.builder()
                .issuer(EMISOR)
                .subject(usuario.id().toString())
                .issuedAt(ahora)
                .expiresAt(expira)
                .claim("nombre", usuario.nombre())
                .claim(ROL, usuario.rol().name());
        if (usuario.sedeId() != null) {
            datos.claim(SEDE, usuario.sedeId().toString());
        }
        String valor = codificador.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), datos.build())).getTokenValue();
        return new Puertos.TokenAcceso(valor, expira);
    }
}
