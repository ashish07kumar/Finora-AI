package com.moneyhad.controller;

import com.moneyhad.dto.ProfileResponse;
import com.moneyhad.dto.ProfileUpdateRequest;
import com.moneyhad.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/profile")
    public ProfileResponse getProfile(Authentication authentication) {
        return userService.getProfile(authentication.getName());
    }

    @PutMapping("/profile")
    public ProfileResponse updateProfile(
            @RequestBody ProfileUpdateRequest request,
            Authentication authentication) {
        return userService.updateProfile(authentication.getName(), request);
    }
}
