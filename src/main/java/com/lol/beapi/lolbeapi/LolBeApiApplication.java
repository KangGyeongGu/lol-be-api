package com.lol.beapi.lolbeapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LolBeApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(LolBeApiApplication.class, args);
    }

}
