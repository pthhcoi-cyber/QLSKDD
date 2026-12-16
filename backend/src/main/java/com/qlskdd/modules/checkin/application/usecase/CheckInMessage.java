package com.qlskdd.modules.checkin.application.usecase;

public record CheckInMessage(String requestId, String code, Long eventId, Long checkerUserId) {}
