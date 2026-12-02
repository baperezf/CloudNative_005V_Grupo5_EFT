package com.proyecto.usuarios_api.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class KafkaUsuarioEventoConsumer {
    private static final Logger logger = LoggerFactory.getLogger(KafkaUsuarioEventoConsumer.class);

    @KafkaListener(topics = "${app.messaging.kafka.topic}")
    public void recibir(UsuarioEvento evento) {
        logger.info("Kafka consumió evento {} para usuario {}", evento.tipoEvento(), evento.id());
    }
}
