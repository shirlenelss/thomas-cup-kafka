package com.thomascup.config;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Producer factories must reflect spring.kafka.producer.* from application.properties. */
class KafkaProducerConfigTest {

    @Configuration
    @EnableConfigurationProperties(KafkaProperties.class)
    static class PropsConfig {}

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer()) // loads application.properties
            .withUserConfiguration(PropsConfig.class, KafkaProducerConfig.class);

    @Test
    void bothFactoriesUseApplicationProperties() {
        runner.run(ctx -> {
            for (String bean : new String[]{"producerFactory", "matchHeadProducerFactory"}) {
                Map<String, Object> cfg = ctx.getBean(bean, DefaultKafkaProducerFactory.class).getConfigurationProperties();
                assertThat(cfg.get(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG).toString())
                        .contains("localhost:9092").contains("localhost:9093").contains("localhost:9094");
                assertThat(cfg.get(ProducerConfig.ACKS_CONFIG)).isEqualTo("all");
                assertThat(cfg.get(ProducerConfig.RETRIES_CONFIG)).isEqualTo(Integer.MAX_VALUE);
                assertThat(String.valueOf(cfg.get(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG))).isEqualTo("true");
                assertThat(String.valueOf(cfg.get(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION))).isEqualTo("5");
                assertThat(String.valueOf(cfg.get(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG))).isEqualTo("120000");
                assertThat(String.valueOf(cfg.get(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG))).isEqualTo("30000");
                assertThat(String.valueOf(cfg.get(ProducerConfig.RETRY_BACKOFF_MS_CONFIG))).isEqualTo("100");
                assertThat(String.valueOf(cfg.get(ProducerConfig.LINGER_MS_CONFIG))).isEqualTo("10");
                assertThat(String.valueOf(cfg.get(ProducerConfig.BATCH_SIZE_CONFIG))).isEqualTo("16384");
                assertThat(String.valueOf(cfg.get(ProducerConfig.BUFFER_MEMORY_CONFIG))).isEqualTo("33554432");
                assertThat(cfg.get(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG)).isEqualTo(StringSerializer.class);
                assertThat(cfg.get(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG)).isEqualTo(JsonSerializer.class);
            }
        });
    }
}
