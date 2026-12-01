package com.vicinc.gamedaytmbackend;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class GameDayTmBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(GameDayTmBackendApplication.class, args);
    }

}
