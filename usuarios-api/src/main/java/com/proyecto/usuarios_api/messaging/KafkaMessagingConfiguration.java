package com.proyecto.usuarios_api.messaging;

import org.apache.kafka.clients.CommonClientConfigs;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableKafka
public class KafkaMessagingConfiguration {

    @Bean
    ProducerFactory<String, UsuarioEvento> usuarioEventoProducerFactory(
            @Value("${spring.kafka.bootstrap-servers:localhost:9092}") String bootstrapServers,
            @Value("${spring.kafka.producer.key-serializer:org.apache.kafka.common.serialization.StringSerializer}")
            String keySerializer,
            @Value("${spring.kafka.producer.value-serializer:org.springframework.kafka.support.serializer.JacksonJsonSerializer}")
            String valueSerializer,
            @Value("${spring.kafka.producer.acks:all}") String acknowledgments) {
        Map<String, Object> properties = new HashMap<>();
        properties.put(CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, keySerializer);
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, valueSerializer);
        properties.put(ProducerConfig.ACKS_CONFIG, acknowledgments);
        properties.put("spring.json.add.type.headers", false);
        return new DefaultKafkaProducerFactory<>(properties);
    }

    @Bean
    KafkaTemplate<String, UsuarioEvento> usuarioEventoKafkaTemplate(
            ProducerFactory<String, UsuarioEvento> usuarioEventoProducerFactory) {
        return new KafkaTemplate<>(usuarioEventoProducerFactory);
    }

    @Bean
    ConsumerFactory<String, UsuarioEvento> usuarioEventoConsumerFactory(
            @Value("${spring.kafka.bootstrap-servers:localhost:9092}") String bootstrapServers,
            @Value("${spring.kafka.consumer.group-id:usuarios-api}") String groupId,
            @Value("${spring.kafka.consumer.auto-offset-reset:earliest}") String autoOffsetReset,
            @Value("${spring.kafka.consumer.key-deserializer:org.apache.kafka.common.serialization.StringDeserializer}")
            String keyDeserializer,
            @Value("${spring.kafka.consumer.value-deserializer:org.springframework.kafka.support.serializer.JacksonJsonDeserializer}")
            String valueDeserializer,
            @Value("${spring.kafka.consumer.properties.spring.json.trusted.packages:com.proyecto.usuarios_api.messaging}")
            String trustedPackages) {
        Map<String, Object> properties = new HashMap<>();
        properties.put(CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, autoOffsetReset);
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, keyDeserializer);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, valueDeserializer);
        properties.put("spring.json.trusted.packages", trustedPackages);
        properties.put("spring.json.value.default.type", UsuarioEvento.class.getName());
        properties.put("spring.json.use.type.headers", false);
        return new DefaultKafkaConsumerFactory<>(properties);
    }

    @Bean
    ConcurrentKafkaListenerContainerFactory<String, UsuarioEvento> kafkaListenerContainerFactory(
            ConsumerFactory<String, UsuarioEvento> usuarioEventoConsumerFactory) {
        ConcurrentKafkaListenerContainerFactory<String, UsuarioEvento> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(usuarioEventoConsumerFactory);
        return factory;
    }
}
