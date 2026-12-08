package com.example.voie;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

import static reactor.netty.http.HttpConnectionLiveness.log;

@SpringBootApplication
@EnableCaching
public class VoieApplication {

    public static void main(String[] args) {
        SpringApplication.run(VoieApplication.class, args);
        log.info("====== VOIE STARTED SUCCESSFULLY ======");
    }
}
