package com.moneyhad.controller;

import com.moneyhad.dto.LoginRequest;
import com.moneyhad.dto.LoginResponse;
import com.moneyhad.dto.RegisterRequest;
import com.moneyhad.dto.ResetPasswordRequest;
import com.moneyhad.dto.VerifyOtpRequest;
import com.moneyhad.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public String register(@RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
        return userService.registerUser(request, extractClientIp(httpRequest));
    }

    @PostMapping("/verify-otp")
    public String verifyOtp(@RequestBody VerifyOtpRequest request) {
        return userService.verifyOtp(request.getEmail(), request.getOtp());
    }

    @PostMapping("/resend-otp")
    public String resendOtp(@RequestBody Map<String, String> body, HttpServletRequest httpRequest) {
        String email = body != null ? body.get("email") : null;
        return userService.resendOtp(email, extractClientIp(httpRequest));
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        return userService.loginUser(request);
    }

    @PostMapping("/forgot-password")
    public Map<String, Object> forgotPassword(
            @RequestBody Map<String, String> body,
            HttpServletRequest httpRequest) {
        String email = body != null ? body.get("email") : null;
        return userService.requestPasswordReset(email, extractClientIp(httpRequest));
    }

    @PostMapping("/verify-reset-otp")
    public Map<String, Object> verifyResetOtp(@RequestBody VerifyOtpRequest request) {
        return userService.verifyPasswordResetOtp(request.getEmail(), request.getOtp());
    }

    @PostMapping("/reset-password")
    public Map<String, Object> resetPassword(@RequestBody ResetPasswordRequest request) {
        return userService.resetPassword(request);
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return "unknown";
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
