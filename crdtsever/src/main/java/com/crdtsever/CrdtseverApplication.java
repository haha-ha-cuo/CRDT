package com.crdtsever;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CrdtseverApplication {

    public static void main(String[] args) {
        SpringApplication.run(CrdtseverApplication.class, args);
    }
}
