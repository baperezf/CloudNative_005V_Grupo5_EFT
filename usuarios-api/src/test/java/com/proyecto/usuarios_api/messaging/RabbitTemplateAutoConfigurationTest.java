package com.proyecto.usuarios_api.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class RabbitTemplateAutoConfigurationTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    org.springframework.boot.rabbitmq.autoconfigure.RabbitAutoConfiguration.class))
            .withUserConfiguration(RabbitMessagingConfiguration.class)
            .withPropertyValues(
                    "spring.rabbitmq.dynamic=false",
                    "app.messaging.rabbit.exchange=usuarios.test.exchange",
                    "app.messaging.rabbit.queue=usuarios.test.queue",
                    "app.messaging.rabbit.routing-key=usuarios.test",
                    "app.messaging.kafka.topic=usuarios.test");

    @Test
    void rabbitStarterProvidesRabbitTemplateWithJsonConverter() {
        contextRunner.run(context -> {
            assertNotNull(context.getBean(RabbitTemplate.class));
            assertInstanceOf(
                    JacksonJsonMessageConverter.class,
                    context.getBean(RabbitTemplate.class).getMessageConverter());
        });
    }
}
