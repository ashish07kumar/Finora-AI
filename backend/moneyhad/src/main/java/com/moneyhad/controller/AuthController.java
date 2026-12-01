package com.moneyhad.controller;

import com.moneyhad.dto.LoginRequest;
import com.moneyhad.dto.LoginResponse;
import com.moneyhad.dto.RegisterRequest;
import com.moneyhad.dto.VerifyOtpRequest;
import com.moneyhad.service.UserService;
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
    public String register(@RequestBody RegisterRequest request) {
        return userService.registerUser(request);
    }

    @PostMapping("/verify-otp")
    public String verifyOtp(@RequestBody VerifyOtpRequest request) {
        return userService.verifyOtp(request.getEmail(), request.getOtp());
    }

    @PostMapping("/resend-otp")
    public String resendOtp(@RequestBody Map<String, String> body) {
        return userService.resendOtp(body != null ? body.get("email") : null);
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        return userService.loginUser(request);
    }
}
