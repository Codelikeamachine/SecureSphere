package com.securesphere;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.securesphere")
public class SecureSphereApplication {
    public static void main(String[] args) {
        SpringApplication.run(SecureSphereApplication.class, args);
    }
}
