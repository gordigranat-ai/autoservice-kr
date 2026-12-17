package ru.mirea.autoservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;







@SpringBootApplication
@ConfigurationPropertiesScan
public class AutoServiceApplication {

    




    public static void main(String[] args) {
        SpringApplication.run(AutoServiceApplication.class, args);
    }
}
