package com.moneyhad.controller;

import com.moneyhad.dto.GoalRequest;
import com.moneyhad.dto.GoalResponse;
import com.moneyhad.service.GoalService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/goal")
public class GoalController {

    private final GoalService goalService;

    public GoalController(GoalService goalService) {
        this.goalService = goalService;
    }

    @PostMapping("/save")
    public String saveGoal(
            @RequestBody GoalRequest request,
            Authentication authentication) {
        return goalService.saveGoal(request, authentication.getName());
    }

    @GetMapping
    public GoalResponse getGoal(Authentication authentication) {
        return goalService.getGoal(authentication.getName());
    }

    @DeleteMapping
    public String deleteGoal(Authentication authentication) {
        return goalService.deleteGoal(authentication.getName());
    }
}
