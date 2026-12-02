package co.posgomez.api;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Clock;

/** Web setup shared by the cloud and the station: clock, CORS and the Swagger UI description. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String[] origins;

    WebConfig(@Value("${pos.cors.origins}") String[] origins) {
        this.origins = origins;
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "DELETE");
    }

    /** Shown by Swagger UI at /swagger-ui.html. */
    @Bean
    OpenAPI apiDocumentation(@Value("${spring.application.name}") String application) {
        return new OpenAPI().info(new Info()
                .title("POS Gómez — " + application)
                .version("0.1.0")
                .description("Backend API. The cloud and the station expose the same use cases; the station also syncs."));
    }
}
