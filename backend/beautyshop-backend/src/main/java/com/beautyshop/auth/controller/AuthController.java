
package com.beautyshop.auth.controller;

import com.beautyshop.auth.dto.LoginRequest;
import com.beautyshop.auth.dto.LoginResponse;
import com.beautyshop.auth.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final ConcurrentHashMap<String, AtomicInteger> failedLogins =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> lockedUntil =
            new ConcurrentHashMap<>();

    private static final int MAX_FAILED_LOGIN_ATTEMPTS = 5;
    private static final long LOGIN_LOCKOUT_MILLIS = 15 * 60 * 1000;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // =========================================
    // ĐĂNG NHẬP
    // =========================================

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        try {
            String usernameKey = loginKey(request);
            long now = System.currentTimeMillis();
            Long locked = lockedUntil.get(usernameKey);

            if (locked != null && locked > now) {
                long remainingMinutes = (locked - now + 59_999) / 60_000;
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of(
                        "success", false,
                        "message", "Tài khoản tạm khóa do đăng nhập sai quá nhiều. Thử lại sau "
                                + remainingMinutes + " phút."
                ));
            }

            if (locked != null) {
                lockedUntil.remove(usernameKey);
                failedLogins.remove(usernameKey);
            }

            LoginResponse.UserInfo user = authService.login(
                    request.username(),
                    request.password()
            );
            failedLogins.remove(usernameKey);
            lockedUntil.remove(usernameKey);

            // Hủy Session cũ.
            HttpSession oldSession =
                    httpRequest.getSession(false);

            if (oldSession != null) {
                oldSession.invalidate();
            }

            // Tạo Session mới.
            HttpSession session =
                    httpRequest.getSession(true);

            session.setMaxInactiveInterval(8 * 60 * 60);

            session.setAttribute("AUTH_USER", user);

            session.setAttribute(
                    "MUST_CHANGE_PASSWORD",
                    user.mustChangePassword()
            );

            return ResponseEntity.ok(
                    new LoginResponse(
                            true,
                            user.mustChangePassword()
                                    ? "Đăng nhập thành công. Vui lòng đổi mật khẩu."
                                    : "Đăng nhập thành công.",
                            user
                    )
            );

        } catch (IllegalArgumentException e) {
            String usernameKey = loginKey(request);
            int attempts = failedLogins
                    .computeIfAbsent(usernameKey, key -> new AtomicInteger())
                    .incrementAndGet();

            if (attempts >= MAX_FAILED_LOGIN_ATTEMPTS) {
                lockedUntil.put(
                        usernameKey,
                        System.currentTimeMillis() + LOGIN_LOCKOUT_MILLIS
                );
            }

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "success", false,
                            "message", e.getMessage()
                    ));
        }
    }

    // =========================================
    // KIỂM TRA ĐĂNG NHẬP
    // =========================================

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(
            HttpServletRequest request) {

        HttpSession session =
                request.getSession(false);

        if (session == null) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "success", false,
                            "message", "Bạn chưa đăng nhập."
                    ));
        }

        Object user = session.getAttribute("AUTH_USER");

        if (user == null) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "success", false,
                            "message", "Phiên đăng nhập không hợp lệ."
                    ));
        }

        boolean mustChangePassword = Boolean.TRUE.equals(
                session.getAttribute("MUST_CHANGE_PASSWORD")
        );

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "user", user,
                        "mustChangePassword", mustChangePassword
                )
        );
    }

    // =========================================
    // ĐỔI MẬT KHẨU
    // =========================================

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @RequestBody Map<String, String> requestBody,
            HttpServletRequest request) {

        HttpSession session =
                request.getSession(false);

        if (session == null) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "success", false,
                            "message", "Bạn chưa đăng nhập."
                    ));
        }

        Object userObject =
                session.getAttribute("AUTH_USER");

        if (!(userObject instanceof LoginResponse.UserInfo user)) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "success", false,
                            "message", "Phiên đăng nhập không hợp lệ."
                    ));
        }

        String currentPassword =
                requestBody.get("currentPassword");

        String newPassword =
                requestBody.get("newPassword");

        String confirmPassword =
                requestBody.get("confirmPassword");

        if (newPassword == null
                || !newPassword.equals(confirmPassword)) {

            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "success", false,
                            "message", "Mật khẩu xác nhận không khớp."
                    ));
        }

        try {
            authService.changePassword(
                    user.id(),
                    currentPassword,
                    newPassword
            );

            // Cập nhật trạng thái Session.
            LoginResponse.UserInfo updatedUser =
                    new LoginResponse.UserInfo(
                            user.id(),
                            user.employeeId(),
                            user.username(),
                            user.fullName(),
                            user.role(),
                            user.branchId(),
                            false
                    );

            session.setAttribute("AUTH_USER", updatedUser);

            session.setAttribute(
                    "MUST_CHANGE_PASSWORD",
                    false
            );

            return ResponseEntity.ok(
                    Map.of(
                            "success", true,
                            "message", "Đổi mật khẩu thành công.",
                            "mustChangePassword", false
                    )
            );

        } catch (IllegalArgumentException e) {

            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "success", false,
                            "message", e.getMessage()
                    ));
        }
    }

    // =========================================
    // ĐĂNG XUẤT
    // =========================================

    @PostMapping("/logout")
    public ResponseEntity<?> logout(
            HttpServletRequest request) {

        HttpSession session =
                request.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        return ResponseEntity.ok(
                Map.of(
                        "success", true,
                        "message", "Đã đăng xuất."
                )
        );
    }

    private String loginKey(LoginRequest request) {
        if (request == null || request.username() == null) {
            return "";
        }
        return request.username().trim().toLowerCase(java.util.Locale.ROOT);
    }
}
