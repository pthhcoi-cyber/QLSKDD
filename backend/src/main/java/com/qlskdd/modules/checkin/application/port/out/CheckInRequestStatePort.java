package com.qlskdd.modules.checkin.application.port.out;

import com.qlskdd.modules.checkin.presentation.dto.CheckInRes;

public interface CheckInRequestStatePort {
    String reserve(String requestId, String ticketCode);
    CheckInRes find(String requestId);
    void save(String requestId, CheckInRes result);
    void release(String requestId, String ticketCode);
}
