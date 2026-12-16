package com.qlskdd.modules.checkin.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "app.checkin.async.enabled", havingValue = "true")
public class CheckInQueueConfiguration {
    public static final String REQUEST_QUEUE = "qlskdd.checkin.requests";
    public static final String RETRY_QUEUE = "qlskdd.checkin.retry";

    @Bean
    Queue checkInRequestQueue() {
        return QueueBuilder.durable(REQUEST_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(RETRY_QUEUE)
                .build();
    }

    @Bean
    Queue checkInRetryQueue() {
        return QueueBuilder.durable(RETRY_QUEUE)
                .ttl(3000)
                .deadLetterExchange("")
                .deadLetterRoutingKey(REQUEST_QUEUE)
                .build();
    }

    @Bean
    MessageConverter checkInMessageConverter(ObjectMapper mapper) {
        return new Jackson2JsonMessageConverter(mapper);
    }

    @Bean
    org.springframework.amqp.rabbit.core.RabbitTemplate checkInRabbitTemplate(
            ConnectionFactory connectionFactory, MessageConverter checkInMessageConverter) {
        var template = new org.springframework.amqp.rabbit.core.RabbitTemplate(connectionFactory);
        template.setMessageConverter(checkInMessageConverter);
        template.setMandatory(true);
        return template;
    }

    @Bean
    SimpleRabbitListenerContainerFactory checkInListenerFactory(
            ConnectionFactory connectionFactory, MessageConverter checkInMessageConverter) {
        var factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(checkInMessageConverter);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
