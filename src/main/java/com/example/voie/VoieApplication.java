package com.example.voie;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
@EnableCaching
public class VoieApplication {

    private static final String ANSI_BOLD_GREEN = "\u001B[1;32m";
    private static final String ANSI_RESET = "\u001B[0m";

    public static void main(String[] args) {
        ConfigurableApplicationContext ctx = SpringApplication.run(VoieApplication.class, args);
        String dbHost = ctx.getEnvironment().getProperty("MYSQL_HOST", "localhost");
        String dbPort = ctx.getEnvironment().getProperty("MYSQL_PORT", "3306");
        System.out.println("====== VOIE STARTED SUCCESSFULLY ======");
    }
}
