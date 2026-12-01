package co.edu.uts.streamnova;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class StreamNovaApplication {
    public static void main(String[] args) {
        SpringApplication.run(StreamNovaApplication.class, args);
    }
}
