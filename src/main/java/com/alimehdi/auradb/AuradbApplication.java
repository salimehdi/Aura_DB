package com.alimehdi.auradb;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class AuradbApplication {

    public static void main(String[] args) {
       SpringApplication.run(AuradbApplication.class, args);
    }

}
