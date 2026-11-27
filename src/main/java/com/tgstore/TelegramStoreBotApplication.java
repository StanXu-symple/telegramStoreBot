package com.tgstore;

import com.tgstore.config.DataDirectoryInitializer;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TelegramStoreBotApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(TelegramStoreBotApplication.class);
        app.addInitializers(new DataDirectoryInitializer());
        app.run(args);
    }
}
