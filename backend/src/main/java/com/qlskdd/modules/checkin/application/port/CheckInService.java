package com.qlskdd.modules.checkin.application.port;

import com.qlskdd.modules.checkin.presentation.dto.CheckInRes;

public interface CheckInService {

    // B4.1-T3: điểm danh 1 lượt đăng ký. Ném BusinessException với errorCode tương ứng
    // cho các nhánh bị từ chối (INVALID_TICKET 404, WRONG_EVENT 400, ALREADY_CHECKED_IN
    // 409, lượt đăng ký đã huỷ 409) — chỉ nhánh hợp lệ mới trả về CheckInRes.
    CheckInRes checkIn(Long registrationId, Long eventId);

    // B4.5-T3: điểm danh bằng mã (quét QR hoặc nhập tay) — tái sử dụng đúng 5 nhánh xử lý
    // của checkIn(), chỉ khác cách tìm lượt đăng ký (theo code thay vì registrationId).
    CheckInRes checkInByCode(String code, Long eventId);

    CheckInRes processQueued(String requestId, String code, Long eventId, Long checkerUserId);
}
