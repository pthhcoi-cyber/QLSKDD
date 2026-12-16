package com.qlskdd.modules.auth.application.port;

import com.qlskdd.modules.auth.presentation.dto.ChangePasswordReq;
import com.qlskdd.modules.auth.presentation.dto.UserReq;
import com.qlskdd.shared.presentation.dto.PageRes;
import com.qlskdd.modules.auth.presentation.dto.UserRes;
import org.springframework.data.domain.Pageable;

public interface UserService {
    PageRes<UserRes> getUsers(String keyword, Pageable pageable);

    UserRes getById(Long id);

    UserRes create(UserReq req);

    UserRes update(Long id, UserReq req);

    UserRes toggleStatus(Long id);

    // B1.5-T1: đổi mật khẩu của chính người đang đăng nhập (lấy từ SecurityContext)
    void changePassword(ChangePasswordReq req);
}
