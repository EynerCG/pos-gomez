package co.joyeriapos.api;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Solo los orígenes configurados (la web en Cloudflare, Vite en desarrollo y Tauri) pueden llamar la API. */
@Configuration
class CorsConfig implements WebMvcConfigurer {

    private final String[] origenes;

    CorsConfig(@Value("${pos.cors.origenes}") String[] origenes) {
        this.origenes = origenes;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(origenes)
                .allowedMethods("GET", "POST", "PUT", "DELETE");
    }
}
