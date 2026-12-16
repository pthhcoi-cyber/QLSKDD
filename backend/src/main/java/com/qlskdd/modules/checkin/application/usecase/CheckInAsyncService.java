package com.qlskdd.modules.checkin.application.usecase;

import com.qlskdd.modules.checkin.application.port.out.CheckInMessagePublisher;
import com.qlskdd.modules.checkin.application.port.out.CheckInRequestStatePort;
import com.qlskdd.modules.checkin.domain.model.CheckInStatus;
import com.qlskdd.modules.checkin.presentation.dto.CheckInRes;
import com.qlskdd.modules.qrcode.application.TicketQrSigner;
import com.qlskdd.shared.exception.BusinessException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@ConditionalOnProperty(name = "app.checkin.async.enabled", havingValue = "true")
public class CheckInAsyncService {
    private final TicketQrSigner qrSigner;
    private final CheckInRequestStatePort statePort;
    private final CheckInMessagePublisher publisher;

    public CheckInAsyncService(TicketQrSigner qrSigner, CheckInRequestStatePort statePort,
                               CheckInMessagePublisher publisher) {
        this.qrSigner = qrSigner;
        this.statePort = statePort;
        this.publisher = publisher;
    }

    public CheckInRes submit(String signedQr, Long eventId, Long checkerUserId) {
        String code = qrSigner.verifyAndReadCode(signedQr);
        if (code == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Mã QR không hợp lệ",
                    CheckInStatus.INVALID_TICKET.name());
        }

        String requestId = UUID.randomUUID().toString();
        String existingRequest;
        try {
            existingRequest = statePort.reserve(requestId, code + ":" + eventId);
            if (existingRequest == null) {
                throw new IllegalStateException("Không lấy được mã yêu cầu đã tiếp nhận");
            }
            if (!requestId.equals(existingRequest)) {
                CheckInRes existing = statePort.find(existingRequest);
                return existing != null ? existing : pending(existingRequest);
            }
        } catch (RuntimeException ex) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Không thể lưu trạng thái yêu cầu. Vui lòng thử lại.", "CHECKIN_STATE_UNAVAILABLE");
        }

        try {
            publisher.publish(new CheckInMessage(requestId, code, eventId, checkerUserId));
            return pending(requestId);
        } catch (RuntimeException ex) {
            try { statePort.release(requestId, code + ":" + eventId); } catch (RuntimeException ignored) { /* TTL tự dọn nếu Redis đang lỗi. */ }
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Chưa thể tiếp nhận điểm danh. Vui lòng thử lại.", "CHECKIN_QUEUE_UNAVAILABLE");
        }
    }

    public CheckInRes status(String requestId) {
        CheckInRes result;
        try {
            result = statePort.find(requestId);
        } catch (RuntimeException ex) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Tạm thời không đọc được trạng thái điểm danh.", "CHECKIN_STATE_UNAVAILABLE");
        }
        if (result == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu điểm danh");
        }
        return result;
    }

    private CheckInRes pending(String requestId) {
        return CheckInRes.builder().requestId(requestId).status(CheckInStatus.PENDING)
                .message("Đã tiếp nhận yêu cầu điểm danh, đang chờ xác nhận.").build();
    }
}
