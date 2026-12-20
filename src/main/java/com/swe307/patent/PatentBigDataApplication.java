package com.swe307.patent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class PatentBigDataApplication {

    public static void main(String[] args) {
        SpringApplication.run(PatentBigDataApplication.class, args);
    }
}
