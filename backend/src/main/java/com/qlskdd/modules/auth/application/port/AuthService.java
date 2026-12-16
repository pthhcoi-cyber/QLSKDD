package com.qlskdd.modules.auth.application.port;

import com.qlskdd.modules.auth.presentation.dto.LoginReq;
import com.qlskdd.modules.auth.presentation.dto.ProfileReq;
import com.qlskdd.modules.auth.presentation.dto.LoginRes;

public interface AuthService {
    LoginRes login(LoginReq request);
    
    // Bổ sung phương thức lấy thông tin user hiện tại
    LoginRes.UserLoginInfo getCurrentUserInfo(String username);

    // Người dùng tự cập nhật hồ sơ của chính mình (họ tên, điện thoại, ảnh đại diện)
    LoginRes.UserLoginInfo updateProfile(String username, ProfileReq request);
}