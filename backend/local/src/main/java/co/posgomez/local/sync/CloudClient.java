package co.posgomez.local.sync;

import co.posgomez.local.station.StationCredentialsConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * HTTP client to the cloud API. Short timeouts: without internet it must fail fast. The station id and secret
 * are read on every request from the protected store, so replacing them takes effect without a restart.
 */
@Component
class CloudClient {

    private final RestClient client;

    CloudClient(@Value("${pos.cloud.url}") String cloudUrl, StationCredentialsConfig.Current credentials) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        // The cloud on Render Free can take up to a minute to wake up.
        factory.setReadTimeout(Duration.ofSeconds(70));
        this.client = RestClient.builder().baseUrl(cloudUrl).requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    credentials.get().ifPresent(c -> {
                        request.getHeaders().set("X-Station-Id", c.stationId());
                        request.getHeaders().set("X-Station-Secret", c.secret());
                    });
                    return execution.execute(request, body);
                })
                .build();
    }

    <T> T post(String path, Object body, ParameterizedTypeReference<T> type) {
        return client.post().uri(path).body(body).retrieve().body(type);
    }

    <T> T get(String path, Class<T> type) {
        return client.get().uri(path).retrieve().body(type);
    }
}
