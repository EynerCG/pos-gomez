package co.joyeriapos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Servidor de la caja. Corre en el PC (más adelante como binario nativo dentro de Tauri),
 * guarda en SQLite y sincroniza con la nube cuando hay internet.
 */
@SpringBootApplication
@EnableScheduling
public class LocalApplication {

    public static void main(String[] args) throws IOException {
        // SQLite no crea carpetas: se prepara la carpeta de datos antes de arrancar.
        String carpeta = System.getenv().getOrDefault("POS_DATOS",
                Path.of(System.getProperty("user.home"), ".pos-gomez").toString());
        Files.createDirectories(Path.of(carpeta));
        System.setProperty("pos.datos", carpeta);
        SpringApplication.run(LocalApplication.class, args);
    }
}
