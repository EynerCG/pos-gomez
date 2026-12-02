package co.posgomez.local.sync;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** HTTP client to the cloud API. Short timeouts: without internet it must fail fast. */
@Component
class CloudClient {

    private final RestClient client;

    /**
     * @param stationId     identifier the cloud gave when registering this station (POS_STATION_ID)
     * @param stationSecret secret the cloud gave when registering it (POS_STATION_SECRET); without it the cloud
     *                      answers 401
     */
    CloudClient(@Value("${pos.cloud.url}") String cloudUrl, @Value("${pos.station.id:}") String stationId,
                @Value("${pos.station.secret:}") String stationSecret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        // The cloud on Render Free can take up to a minute to wake up.
        factory.setReadTimeout(Duration.ofSeconds(70));
        this.client = RestClient.builder().baseUrl(cloudUrl).requestFactory(factory)
                .defaultHeader("X-Station-Id", stationId)
                .defaultHeader("X-Station-Secret", stationSecret)
                .build();
    }

    <T> T post(String path, Object body, ParameterizedTypeReference<T> type) {
        return client.post().uri(path).body(body).retrieve().body(type);
    }

    <T> T get(String path, Class<T> type) {
        return client.get().uri(path).retrieve().body(type);
    }
}
