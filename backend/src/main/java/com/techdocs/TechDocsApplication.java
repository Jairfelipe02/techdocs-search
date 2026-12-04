package com.techdocs;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.techdocs.config.AppProperties;

/** Punto de entrada del backend de documentos técnicos. */
@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
@EnableAsync
@EnableScheduling
public class TechDocsApplication {

    public static void main(String[] args) {
        SpringApplication.run(TechDocsApplication.class, args);
    }
}
