package com.demodulator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class DemodulatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemodulatorApplication.class, args);
    }
}
