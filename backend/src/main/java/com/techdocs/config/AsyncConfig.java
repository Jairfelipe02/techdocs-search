package com.techdocs.config;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** Pool dedicado al procesamiento e indexación de documentos. */
@Configuration
public class AsyncConfig {

    public static final String PROCESSING_EXECUTOR = "documentProcessingExecutor";

    /**
     * Crea el executor acotado. Con cola llena rechaza la tarea (se traduce a HTTP 503)
     * para aplicar back-pressure en lugar de crecer sin límite.
     */
    @Bean(name = PROCESSING_EXECUTOR)
    public Executor documentProcessingExecutor(AppProperties properties) {
        AppProperties.Processing cfg = properties.processing();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(cfg.corePoolSize());
        executor.setMaxPoolSize(cfg.maxPoolSize());
        executor.setQueueCapacity(cfg.queueCapacity());
        executor.setThreadNamePrefix("doc-proc-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }
}
