package com.proyecto.usuarios_api.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableRabbit
public class RabbitMessagingConfiguration {

    @Bean
    TopicExchange usuarioEventosExchange(
            @Value("${app.messaging.rabbit.exchange}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    Queue usuarioEventosQueue(@Value("${app.messaging.rabbit.queue}") String queueName) {
        return QueueBuilder.durable(queueName).build();
    }

    @Bean
    Binding usuarioEventosBinding(
            Queue usuarioEventosQueue,
            TopicExchange usuarioEventosExchange,
            @Value("${app.messaging.rabbit.routing-key}") String routingKey) {
        return BindingBuilder.bind(usuarioEventosQueue)
                .to(usuarioEventosExchange)
                .with(routingKey);
    }

    @Bean
    MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
