package com.proyecto.usuarios_api.messaging;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class UsuarioEventoPublisher {
    private static final long PUBLISH_TIMEOUT_SECONDS = 10;

    private final RabbitTemplate rabbitTemplate;
    private final KafkaTemplate<String, UsuarioEvento> kafkaTemplate;
    private final String rabbitExchange;
    private final String rabbitRoutingKey;
    private final String kafkaTopic;

    public UsuarioEventoPublisher(
            RabbitTemplate rabbitTemplate,
            KafkaTemplate<String, UsuarioEvento> kafkaTemplate,
            @Value("${app.messaging.rabbit.exchange}") String rabbitExchange,
            @Value("${app.messaging.rabbit.routing-key}") String rabbitRoutingKey,
            @Value("${app.messaging.kafka.topic}") String kafkaTopic) {
        this.rabbitTemplate = rabbitTemplate;
        this.kafkaTemplate = kafkaTemplate;
        this.rabbitExchange = rabbitExchange;
        this.rabbitRoutingKey = rabbitRoutingKey;
        this.kafkaTopic = kafkaTopic;
    }

    public void publicar(UsuarioEvento evento) {
        publicarEnRabbit(evento);
        publicarEnKafka(evento);
    }

    private void publicarEnRabbit(UsuarioEvento evento) {
        CorrelationData correlationData = new CorrelationData(UUID.randomUUID().toString());
        try {
            rabbitTemplate.convertAndSend(rabbitExchange, rabbitRoutingKey, evento, correlationData);
            CorrelationData.Confirm confirm =
                    correlationData.getFuture().get(PUBLISH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!confirm.ack()) {
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "RabbitMQ no confirmó la publicación del evento de usuario.");
            }
            if (correlationData.getReturned() != null) {
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "RabbitMQ devolvió el evento de usuario porque no encontró una cola vinculada.");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw publicationFailure("RabbitMQ", exception);
        } catch (ExecutionException | TimeoutException | AmqpException exception) {
            throw publicationFailure("RabbitMQ", exception);
        }
    }

    private void publicarEnKafka(UsuarioEvento evento) {
        try {
            kafkaTemplate.send(kafkaTopic, evento.id().toString(), evento)
                    .get(PUBLISH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw publicationFailure("Kafka", exception);
        } catch (ExecutionException | TimeoutException | KafkaException exception) {
            throw publicationFailure("Kafka", exception);
        }
    }

    private ResponseStatusException publicationFailure(String broker, Exception cause) {
        return new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "No se pudo confirmar la publicación del evento de usuario en " + broker + ".",
                cause);
    }
}
