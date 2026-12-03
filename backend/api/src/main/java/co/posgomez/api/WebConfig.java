package co.posgomez.api;

import co.posgomez.domain.security.Scope;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Clock;

/** Web setup shared by the cloud and the station: clock, CORS and the Swagger UI description. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    static {
        // Scope (who is calling) comes from the session token, not from the request: hide it in Swagger.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(Scope.class);
    }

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

    /**
     * Shown by Swagger UI at /swagger-ui.html. The "Authorize" button takes the accessToken that
     * POST /api/auth/login returns, so every endpoint can be tried from the browser.
     */
    @Bean
    OpenAPI apiDocumentation(@Value("${spring.application.name}") String application) {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("token", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("token"))
                .info(new Info()
                .title("POS Gómez — " + application)
                .version("0.1.0")
                .description("Backend API. The cloud and the station expose the same use cases; the station also syncs."));
    }
}
