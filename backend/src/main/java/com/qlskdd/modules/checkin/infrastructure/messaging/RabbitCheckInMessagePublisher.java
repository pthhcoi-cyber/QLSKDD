package com.qlskdd.modules.checkin.infrastructure.messaging;

import com.qlskdd.modules.checkin.application.port.out.CheckInMessagePublisher;
import com.qlskdd.modules.checkin.application.usecase.CheckInMessage;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "app.checkin.async.enabled", havingValue = "true")
public class RabbitCheckInMessagePublisher implements CheckInMessagePublisher {
    private final RabbitTemplate rabbitTemplate;

    public RabbitCheckInMessagePublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publish(CheckInMessage message) {
        CorrelationData confirmation = new CorrelationData(UUID.randomUUID().toString());
        try {
            rabbitTemplate.convertAndSend("", CheckInQueueConfiguration.REQUEST_QUEUE, message, outgoing -> {
                outgoing.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                return outgoing;
            }, confirmation);
            var result = confirmation.getFuture().get(3, TimeUnit.SECONDS);
            if (!result.isAck()) throw new IllegalStateException("RabbitMQ không xác nhận đã lưu message");
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể ghi nhận yêu cầu vào RabbitMQ", ex);
        }
    }
}
