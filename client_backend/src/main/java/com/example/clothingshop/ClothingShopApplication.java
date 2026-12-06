package com.example.clothingshop;

import com.example.clothingshop.config.DotEnvLoader;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ClothingShopApplication {
    public static void main(String[] args) {
        DotEnvLoader.load();
        SpringApplication.run(ClothingShopApplication.class, args);
    }
}
