package com.epam.gymcrm.infrastructure.workload;

import org.springframework.boot.autoconfigure.web.client.RestClientBuilderConfigurer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * The HTTP client for the Trainer Workload service. Its builder is {@code @LoadBalanced}: a URL with a logical
 * service name ({@code http://trainer-workload-service}) is turned into the address of a live instance taken
 * from the Eureka registry, so no host or port of the other service is written anywhere. The client gives up
 * after the configured connect and read timeouts.
 */
@Configuration
@EnableConfigurationProperties({WorkloadClientProperties.class, WorkloadTimeouts.class})
public class WorkloadClientConfig {

    /** A RestClient builder with Spring Boot's settings (JSON converters) and client-side load balancing. */
    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder(RestClientBuilderConfigurer configurer) {
        return configurer.configure(RestClient.builder());
    }

    /** The client that calls the workload service; its base URL is the logical name from Eureka. */
    @Bean
    public RestClient workloadRestClient(@LoadBalanced RestClient.Builder builder, WorkloadClientProperties properties,
                                         WorkloadTimeouts timeouts) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeouts.connect());
        requestFactory.setReadTimeout(timeouts.read());
        return builder.clone()
                .requestFactory(requestFactory)
                .baseUrl(properties.baseUrl())
                .build();
    }
}
