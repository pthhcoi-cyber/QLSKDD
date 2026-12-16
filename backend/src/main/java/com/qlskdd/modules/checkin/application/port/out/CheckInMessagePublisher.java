package com.qlskdd.modules.checkin.application.port.out;

import com.qlskdd.modules.checkin.application.usecase.CheckInMessage;

public interface CheckInMessagePublisher {
    void publish(CheckInMessage message);
}
