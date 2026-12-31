package com.acme.mapper.config;

import com.acme.mapper.reason.WorkloadProvider;
import java.util.OptionalDouble;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the default {@link WorkloadProvider}, which knows nothing about the query workload.
 * Declare your own {@code WorkloadProvider} bean (for example one that parses slow-query logs)
 * and this default backs off.
 */
@Configuration
public class WorkloadConfig {

    /**
     * Default provider returning no workload information, so ambiguous relationships are left to the AI.
     *
     * @return a provider that always answers "unknown"
     */
    @Bean
    @ConditionalOnMissingBean
    public WorkloadProvider noWorkloadProvider() {
        return (parent, child) -> OptionalDouble.empty();
    }
}
