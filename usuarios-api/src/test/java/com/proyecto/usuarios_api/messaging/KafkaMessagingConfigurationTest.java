package com.proyecto.usuarios_api.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class KafkaMessagingConfigurationTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(KafkaMessagingConfiguration.class, KafkaTemplateProbeConfiguration.class)
            .withPropertyValues(
                    "spring.kafka.bootstrap-servers=localhost:9092",
                    "spring.kafka.consumer.group-id=usuarios-api-test",
                    "spring.kafka.consumer.properties.spring.json.trusted.packages=com.proyecto.usuarios_api.messaging",
                    "app.messaging.kafka.topic=usuarios.eventos");

    @Test
    void createsTypedProducerAndListenerBeansWithoutConnectingToKafka() {
        contextRunner.run(context -> {
            Object kafkaTemplate = context.getBean("usuarioEventoKafkaTemplate");

            assertNotNull(context.getBean("usuarioEventoProducerFactory", ProducerFactory.class));
            assertNotNull(context.getBean("usuarioEventoConsumerFactory", ConsumerFactory.class));
            assertNotNull(context.getBean("kafkaListenerContainerFactory",
                    ConcurrentKafkaListenerContainerFactory.class));
            assertSame(kafkaTemplate, context.getBean(KafkaTemplateProbe.class).kafkaTemplate());
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class KafkaTemplateProbeConfiguration {
        @Bean
        KafkaTemplateProbe kafkaTemplateProbe(KafkaTemplate<String, UsuarioEvento> kafkaTemplate) {
            return new KafkaTemplateProbe(kafkaTemplate);
        }
    }

    record KafkaTemplateProbe(KafkaTemplate<String, UsuarioEvento> kafkaTemplate) {
    }
}
