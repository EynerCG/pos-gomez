package co.joyeriapos.local.sync;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** Cliente HTTP hacia la API en la nube. Tiempos cortos: sin internet debe fallar rápido. */
@Component
class ClienteNube {

    private final RestClient cliente;

    /**
     * @param cajaId      identificador que dio la nube al registrar esta caja (POS_CAJA_ID)
     * @param cajaSecreto secreto que dio la nube al registrarla (POS_CAJA_SECRETO); sin él la nube responde 401
     */
    ClienteNube(@Value("${pos.nube.url}") String urlNube, @Value("${pos.caja.id:}") String cajaId,
                @Value("${pos.caja.secreto:}") String cajaSecreto) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(5));
        // La nube en Render Free puede tardar hasta un minuto en despertar.
        fabrica.setReadTimeout(Duration.ofSeconds(70));
        this.cliente = RestClient.builder().baseUrl(urlNube).requestFactory(fabrica)
                .defaultHeader("X-Caja-Id", cajaId)
                .defaultHeader("X-Caja-Secreto", cajaSecreto)
                .build();
    }

    <T> T post(String ruta, Object cuerpo, ParameterizedTypeReference<T> tipo) {
        return cliente.post().uri(ruta).body(cuerpo).retrieve().body(tipo);
    }

    <T> T get(String ruta, Class<T> tipo) {
        return cliente.get().uri(ruta).retrieve().body(tipo);
    }
}
