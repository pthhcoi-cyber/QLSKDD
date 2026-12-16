package com.qlskdd.modules.events.application.port;

public interface EventPermissionService {
    boolean canManageEvent(String username, Long eventId);
}
