package com.sportbooking.court;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class CourtServiceApplication {

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        // IDEs may start the service from the repository root: keep images in this module either way
        if (System.getenv("UPLOAD_DIR") == null && Files.isDirectory(Path.of("court-service", "uploads"))) {
            System.setProperty("app.upload-dir", "court-service/uploads/courts");
        }
        SpringApplication.run(CourtServiceApplication.class, args);
    }
}
