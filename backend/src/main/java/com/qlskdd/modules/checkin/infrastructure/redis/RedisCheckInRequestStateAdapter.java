package com.qlskdd.modules.checkin.infrastructure.redis;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qlskdd.modules.checkin.application.port.out.CheckInRequestStatePort;
import com.qlskdd.modules.checkin.domain.model.CheckInStatus;
import com.qlskdd.modules.checkin.presentation.dto.CheckInRes;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

@Component
public class RedisCheckInRequestStateAdapter implements CheckInRequestStatePort {
    private static final String STATE_PREFIX = "qlskdd:checkin:request:";
    private static final String DEDUPE_PREFIX = "qlskdd:checkin:dedupe:";

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final Duration ttl;

    public RedisCheckInRequestStateAdapter(StringRedisTemplate redis, ObjectMapper mapper,
            @Value("${app.checkin.async.request-ttl:24h}") Duration ttl) {
        this.redis = redis;
        this.mapper = mapper;
        this.ttl = ttl;
    }

    @Override
    public String reserve(String requestId, String ticketCode) {
        String key = DEDUPE_PREFIX + digest(ticketCode);
        Boolean reserved = redis.opsForValue().setIfAbsent(key, requestId, ttl);
        if (Boolean.TRUE.equals(reserved)) {
            save(requestId, CheckInRes.builder().requestId(requestId).status(CheckInStatus.PENDING)
                    .message("Đã tiếp nhận yêu cầu điểm danh, đang chờ xác nhận.").build());
            return requestId;
        }
        return redis.opsForValue().get(key);
    }

    @Override
    public CheckInRes find(String requestId) {
        String value = redis.opsForValue().get(STATE_PREFIX + requestId);
        if (value == null) return null;
        try {
            return mapper.readValue(value, CheckInRes.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Trạng thái yêu cầu điểm danh bị lỗi", ex);
        }
    }

    @Override
    public void save(String requestId, CheckInRes result) {
        try {
            redis.opsForValue().set(STATE_PREFIX + requestId, mapper.writeValueAsString(result), ttl);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Không thể lưu trạng thái yêu cầu điểm danh", ex);
        }
    }

    @Override
    public void release(String requestId, String ticketCode) {
        redis.delete(STATE_PREFIX + requestId);
        redis.delete(DEDUPE_PREFIX + digest(ticketCode));
    }

    private String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
