package com.example.voie;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class VoieApplication {

    private static final String ANSI_BOLD_GREEN = "\u001B[1;32m";
    private static final String ANSI_RESET = "\u001B[0m";

    public static void main(String[] args) {
        SpringApplication.run(VoieApplication.class, args);
        System.out.println(ANSI_BOLD_GREEN + "====== VOIE STARTED SUCCESSFULLY ======" + ANSI_RESET);
    }
}
