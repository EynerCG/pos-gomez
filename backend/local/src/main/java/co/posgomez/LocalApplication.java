package co.posgomez;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Station server. It runs on the PC (later as a native binary inside Tauri), stores data in SQLite and syncs
 * with the cloud when there is internet.
 */
@SpringBootApplication
@EnableScheduling
public class LocalApplication {

    public static void main(String[] args) throws IOException {
        // SQLite does not create folders: the data folder is prepared before starting.
        String folder = System.getenv().getOrDefault("POS_DATA",
                Path.of(System.getProperty("user.home"), ".pos-gomez").toString());
        Files.createDirectories(Path.of(folder));
        System.setProperty("pos.data", folder);
        SpringApplication.run(LocalApplication.class, args);
    }
}
