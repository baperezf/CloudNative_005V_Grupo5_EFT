package com.proyecto.usuarios_api.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class RabbitUsuarioEventoConsumer {
    private static final Logger logger = LoggerFactory.getLogger(RabbitUsuarioEventoConsumer.class);

    @RabbitListener(queues = "${app.messaging.rabbit.queue}")
    public void recibir(UsuarioEvento evento) {
        logger.info("RabbitMQ consumió evento {} para usuario {}", evento.tipoEvento(), evento.id());
    }
}
