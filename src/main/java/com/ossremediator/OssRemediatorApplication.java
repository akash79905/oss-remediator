package com.ossremediator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class OssRemediatorApplication {
    public static void main(String[] args) {
        SpringApplication.run(OssRemediatorApplication.class, args);
    }
}