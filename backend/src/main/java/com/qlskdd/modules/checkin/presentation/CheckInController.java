package com.qlskdd.modules.checkin.presentation;

import com.qlskdd.modules.checkin.presentation.dto.CheckInByCodeReq;
import com.qlskdd.modules.checkin.presentation.dto.CheckInReq;
import com.qlskdd.shared.presentation.dto.BaseRes;
import com.qlskdd.modules.checkin.presentation.dto.CheckInRes;
import com.qlskdd.modules.checkin.application.port.CheckInService;
import com.qlskdd.modules.checkin.application.usecase.CheckInAsyncService;
import com.qlskdd.modules.auth.infrastructure.security.JwtUserPrincipal;
import com.qlskdd.modules.qrcode.application.TicketQrSigner;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// B4.1-T4: chỉ ADMIN và ORGANIZER được điểm danh — người khác nhận 403
@RestController
@RequestMapping("/api/v1/check-in")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'ORGANIZER')")
public class CheckInController {

    private final CheckInService checkInService;
    private final ObjectProvider<CheckInAsyncService> asyncCheckIn;
    private final TicketQrSigner qrSigner;

    @PostMapping
    public ResponseEntity<BaseRes<CheckInRes>> checkIn(@Valid @RequestBody CheckInReq req) {
        CheckInRes result = checkInService.checkIn(req.getRegistrationId(), req.getEventId());
        return ResponseEntity.ok(BaseRes.success("Điểm danh thành công", result));
    }

    // B4.5-T3: điểm danh bằng mã — quét QR (B4.5-T2 sinh QR chứa đúng code này) hoặc
    // nhập tay khi camera hỏng, tái sử dụng đúng logic của POST /check-in ở trên.
    @PostMapping("/scan")
    public ResponseEntity<BaseRes<CheckInRes>> checkInByCode(
            @Valid @RequestBody CheckInByCodeReq req, Authentication authentication) {
        String submittedCode = req.getCode().trim();
        if (submittedCode.startsWith("v1:")) {
            String ticketCode = qrSigner.verifyAndReadCode(submittedCode);
            if (ticketCode == null) {
                throw new com.qlskdd.shared.exception.BusinessException(
                        HttpStatus.BAD_REQUEST, "Mã QR không hợp lệ", "INVALID_TICKET");
            }
            CheckInAsyncService async = asyncCheckIn.getIfAvailable();
            if (async != null) {
                Object principal = authentication.getPrincipal();
                if (!(principal instanceof JwtUserPrincipal jwtPrincipal)) {
                    throw new com.qlskdd.shared.exception.BusinessException(
                            HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập lại để điểm danh.");
                }
                CheckInRes accepted = async.submit(submittedCode, req.getEventId(), jwtPrincipal.id());
                return ResponseEntity.status(HttpStatus.ACCEPTED)
                        .body(BaseRes.success("Đã tiếp nhận yêu cầu điểm danh", accepted));
            }
            CheckInRes result = checkInService.checkInByCode(ticketCode, req.getEventId());
            return ResponseEntity.ok(BaseRes.success("Điểm danh thành công", result));
        }
        CheckInRes result = checkInService.checkInByCode(submittedCode, req.getEventId());
        return ResponseEntity.ok(BaseRes.success("Điểm danh thành công", result));
    }

    @GetMapping("/requests/{requestId}")
    public ResponseEntity<BaseRes<CheckInRes>> getRequestStatus(@PathVariable String requestId) {
        CheckInAsyncService async = asyncCheckIn.getIfAvailable();
        if (async == null) {
            throw new com.qlskdd.shared.exception.BusinessException(HttpStatus.NOT_FOUND,
                    "Không tìm thấy yêu cầu điểm danh");
        }
        return ResponseEntity.ok(BaseRes.success("Trạng thái điểm danh", async.status(requestId)));
    }
}
