package com.readnest.gamification.controller;

import com.readnest.gamification.dto.ClassLeaderboardResponse;
import com.readnest.gamification.dto.LeaderboardToggleRequest;
import com.readnest.gamification.service.GamificationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/teacher/classes/{classId}/leaderboard")
@PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
public class TeacherLeaderboardController {
    private final GamificationService gamificationService;

    public TeacherLeaderboardController(GamificationService gamificationService) {
        this.gamificationService = gamificationService;
    }

    @GetMapping
    public ClassLeaderboardResponse leaderboard(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return gamificationService.teacherLeaderboard(classId, principal.getUsername());
    }

    @PutMapping
    public ClassLeaderboardResponse setEnabled(
            @PathVariable UUID classId,
            @Valid @RequestBody LeaderboardToggleRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return gamificationService.setLeaderboardEnabled(classId, request.enabled(), principal.getUsername());
    }
}
