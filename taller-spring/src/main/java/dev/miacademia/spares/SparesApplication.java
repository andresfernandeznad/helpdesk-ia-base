package dev.miacademia.spares;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SparesApplication {

    public static void main(String[] args) {
        SpringApplication.run(SparesApplication.class, args);
    }
}
