package com.qlskdd.modules.checkin.application.usecase;

import com.qlskdd.modules.checkin.domain.model.CheckInHistory;
import com.qlskdd.modules.registration.domain.model.Registration;
import com.qlskdd.modules.auth.domain.model.User;
import com.qlskdd.modules.checkin.domain.model.CheckInStatus;
import com.qlskdd.modules.registration.domain.model.RegistrationStatus;
import com.qlskdd.shared.exception.BusinessException;
import com.qlskdd.shared.exception.ResourceNotFoundException;
import com.qlskdd.modules.checkin.presentation.dto.CheckInRes;
import com.qlskdd.modules.checkin.infrastructure.persistence.CheckInHistoryRepository;
import com.qlskdd.modules.registration.infrastructure.persistence.RegistrationRepository;
import com.qlskdd.modules.auth.infrastructure.persistence.UserRepository;
import com.qlskdd.modules.checkin.application.port.CheckInService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
public class CheckInServiceImpl implements CheckInService {

    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    private final RegistrationRepository registrationRepository;
    private final CheckInHistoryRepository checkInHistoryRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public CheckInRes checkIn(Long registrationId, Long eventId) {
        // Bước 1: không tìm thấy lượt đăng ký -> INVALID_TICKET 404
        Registration registration = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                        "Vé không hợp lệ", CheckInStatus.INVALID_TICKET.name()));

        return checkInRegistration(registration, eventId, currentUser(), null);
    }

    @Override
    @Transactional
    public CheckInRes checkInByCode(String code, Long eventId) {
        // B4.5-T3: Bước 1 — không tìm thấy lượt đăng ký ứng với mã -> INVALID_TICKET 404,
        // giống hệt nhánh 1 của checkIn(registrationId), chỉ khác cách tra cứu
        Registration registration = registrationRepository.findByCode(code)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                        "Vé không hợp lệ", CheckInStatus.INVALID_TICKET.name()));

        return checkInRegistration(registration, eventId, currentUser(), null);
    }

    @Override
    @Transactional
    public CheckInRes processQueued(String requestId, String code, Long eventId, Long checkerUserId) {
        var alreadyProcessed = checkInHistoryRepository.findByRequestId(requestId);
        if (alreadyProcessed.isPresent()) return success(alreadyProcessed.get());

        try {
            Registration registration = registrationRepository.findByCode(code)
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                            "Vé không hợp lệ", CheckInStatus.INVALID_TICKET.name()));
            User checker = userRepository.findById(checkerUserId)
                    .orElseThrow(() -> new ResourceNotFoundException("Tài khoản", "id", checkerUserId));
            return checkInRegistration(registration, eventId, checker, requestId);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            Long registrationId = registrationRepository.findByCode(code).orElseThrow().getId();
            var winner = checkInHistoryRepository.findByRegistrationId(registrationId);
            if (winner.isPresent()) {
                if (requestId.equals(winner.get().getRequestId())) return success(winner.get());
                throw new BusinessException(HttpStatus.CONFLICT,
                        "Người này đã điểm danh.", CheckInStatus.ALREADY_CHECKED_IN.name());
            }
            throw ex;
        }
    }

    // B4.5-T3: gộp 4 bước còn lại (wrong event / đã huỷ / đã điểm danh / tạo bản ghi
    // SUCCESS) để checkIn() và checkInByCode() dùng chung đúng 1 logic, không lặp code.
    private CheckInRes checkInRegistration(Registration registration, Long eventId, User checkedBy, String requestId) {
        // Bước 2: lượt đăng ký thuộc sự kiện khác -> WRONG_EVENT 400
        if (!registration.getEvent().getId().equals(eventId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "Lượt đăng ký không thuộc sự kiện này", CheckInStatus.WRONG_EVENT.name());
        }

        // Bước 3: lượt đăng ký đã bị huỷ -> từ chối
        if (registration.getStatus() != RegistrationStatus.ACTIVE) {
            throw new BusinessException(HttpStatus.CONFLICT, "Lượt đăng ký đã bị huỷ");
        }

        // Bước 4: đã điểm danh trước đó -> ALREADY_CHECKED_IN 409, không sinh thêm bản ghi
        checkInHistoryRepository.findByRegistrationId(registration.getId()).ifPresent(existing -> {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Người này đã điểm danh lúc " + existing.getCheckedInAt().format(HHMM),
                    CheckInStatus.ALREADY_CHECKED_IN.name());
        });

        // Bước 5: hợp lệ -> tạo bản ghi SUCCESS
        CheckInHistory history = CheckInHistory.builder()
                .registration(registration)
                .checkedBy(checkedBy)
                .status(CheckInStatus.SUCCESS)
                .requestId(requestId)
                .build();
        history = checkInHistoryRepository.save(history);

        return success(history);
    }

    private CheckInRes success(CheckInHistory history) {
        return CheckInRes.builder()
                .requestId(history.getRequestId())
                .status(CheckInStatus.SUCCESS)
                .message("Điểm danh thành công")
                .registrationId(history.getRegistration().getId())
                .participantName(history.getRegistration().getUser().getFullName())
                .checkedInAt(history.getCheckedInAt())
                .build();
    }

    private User currentUser() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication.getPrincipal();
        if (principal instanceof com.qlskdd.modules.auth.infrastructure.security.JwtUserPrincipal jwtPrincipal) {
            return userRepository.findById(jwtPrincipal.id())
                    .orElseThrow(() -> new ResourceNotFoundException("Tài khoản", "id", jwtPrincipal.id()));
        }
        String username = authentication.getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Tài khoản", "username", username));
    }
}
