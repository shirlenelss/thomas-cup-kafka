package com.thomascup.config;

import com.thomascup.model.MatchHead;
import com.thomascup.model.MatchResult;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.util.Map;

/**
 * Producer factories built from {@code spring.kafka.*} in application.properties,
 * so that file is the single source of producer settings (acks, retries, idempotence,
 * timeouts, batching, serializers). Do not hard-code producer config here.
 */
@Configuration
public class KafkaProducerConfig {

    private final KafkaProperties kafkaProperties;
    private final ObjectProvider<SslBundles> sslBundles;

    public KafkaProducerConfig(KafkaProperties kafkaProperties, ObjectProvider<SslBundles> sslBundles) {
        this.kafkaProperties = kafkaProperties;
        this.sslBundles = sslBundles;
    }

    private Map<String, Object> producerProperties() {
        return kafkaProperties.buildProducerProperties(sslBundles.getIfAvailable());
    }

    @Bean
    public ProducerFactory<String, MatchResult> producerFactory() {
        return new DefaultKafkaProducerFactory<>(producerProperties());
    }

    @Bean
    public KafkaTemplate<String, MatchResult> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }

    //version 2
    @Bean
    public ProducerFactory<String, MatchHead> matchHeadProducerFactory() {
        return new DefaultKafkaProducerFactory<>(producerProperties());
    }

    //version 2
    @Bean
    public KafkaTemplate<String, MatchHead> matchHeadKafkaTemplate() {
        return new KafkaTemplate<>(matchHeadProducerFactory());
    }
}
