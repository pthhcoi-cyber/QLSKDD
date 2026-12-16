package com.qlskdd.modules.registration.presentation.mapper;

import com.qlskdd.modules.events.domain.model.Event;
import com.qlskdd.modules.registration.domain.model.Registration;
import com.qlskdd.modules.registration.domain.model.RegistrationStatus;
import com.qlskdd.shared.presentation.dto.MyRegistrationRes;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class RegistrationMapper {

    // B3.2-T5: dòng dữ liệu cho trang "Sự kiện của tôi"
    public MyRegistrationRes toMyRegistrationRes(Registration registration) {
        Event event = registration.getEvent();
        boolean eventStarted = event.getStartAt() != null && event.getStartAt().isBefore(LocalDateTime.now());
        boolean canCancel = registration.getStatus() == RegistrationStatus.ACTIVE && !eventStarted;

        return MyRegistrationRes.builder()
                .registrationId(registration.getId())
                .code(registration.getCode())
                .registrationStatus(registration.getStatus())
                .registeredAt(registration.getRegisteredAt())
                .eventId(event.getId())
                .eventName(event.getName())
                .location(event.getLocation())
                .startAt(event.getStartAt())
                .endAt(event.getEndAt())
                .eventStatus(event.getStatus())
                .canCancel(canCancel)
                .build();
    }
}
