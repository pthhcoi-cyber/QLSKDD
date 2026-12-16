package com.qlskdd.modules.checkin.infrastructure.messaging;

import com.qlskdd.modules.checkin.application.port.CheckInService;
import com.qlskdd.modules.checkin.application.port.out.CheckInRequestStatePort;
import com.qlskdd.modules.checkin.application.usecase.CheckInMessage;
import com.qlskdd.modules.checkin.domain.model.CheckInStatus;
import com.qlskdd.modules.checkin.presentation.dto.CheckInRes;
import com.qlskdd.shared.exception.BusinessException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.checkin.async.enabled", havingValue = "true")
public class CheckInMessageConsumer {
    private final CheckInService checkInService;
    private final CheckInRequestStatePort statePort;

    public CheckInMessageConsumer(CheckInService checkInService, CheckInRequestStatePort statePort) {
        this.checkInService = checkInService;
        this.statePort = statePort;
    }

    @RabbitListener(queues = CheckInQueueConfiguration.REQUEST_QUEUE, containerFactory = "checkInListenerFactory")
    public void consume(CheckInMessage message) {
        try {
            CheckInRes completed = checkInService.processQueued(message.requestId(), message.code(),
                    message.eventId(), message.checkerUserId());
            statePort.save(message.requestId(), completed);
        } catch (BusinessException ex) {
            CheckInStatus status = switch (ex.getErrorCode() == null ? "" : ex.getErrorCode()) {
                case "ALREADY_CHECKED_IN" -> CheckInStatus.ALREADY_CHECKED_IN;
                case "INVALID_TICKET" -> CheckInStatus.INVALID_TICKET;
                case "WRONG_EVENT" -> CheckInStatus.WRONG_EVENT;
                default -> CheckInStatus.REJECTED;
            };
            statePort.save(message.requestId(), CheckInRes.builder().requestId(message.requestId())
                    .status(status).message(ex.getMessage()).build());
        }
    }
}
