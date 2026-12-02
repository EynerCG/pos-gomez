package co.joyeriapos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API en la nube. Está en el paquete raíz para que Spring encuentre los módulos
 * persistencia (co.joyeriapos.persistencia) y api (co.joyeriapos.api).
 */
@SpringBootApplication
public class ServidorApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServidorApplication.class, args);
    }
}
