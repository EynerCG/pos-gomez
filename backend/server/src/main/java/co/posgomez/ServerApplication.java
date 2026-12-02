package co.posgomez;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Cloud API. It lives in the root package so Spring finds the persistence (co.posgomez.persistence) and
 * api (co.posgomez.api) modules.
 */
@SpringBootApplication
public class ServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ServerApplication.class, args);
    }
}
