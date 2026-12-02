package co.joyeriapos.api;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Datos que muestra Swagger UI en /swagger-ui.html (nube y caja). */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI documentacionApi(@Value("${spring.application.name}") String aplicacion) {
        return new OpenAPI().info(new Info()
                .title("POS compraventa de oro — " + aplicacion)
                .version("0.1.0")
                .description("API del backend. La nube y la caja exponen los mismos casos de uso; la caja además sincroniza."));
    }
}
