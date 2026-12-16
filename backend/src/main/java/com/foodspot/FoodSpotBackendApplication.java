package com.foodspot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FoodSpotBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(FoodSpotBackendApplication.class, args);
    }
}
