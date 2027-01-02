package dev.miacademia.visits;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class VisitsApplication {
  public static void main(String[] args) {
    SpringApplication.run(VisitsApplication.class, args);
  }
}
