package com.readnest.gamification.controller;

import com.readnest.gamification.dto.StudentBadgesResponse;
import com.readnest.gamification.dto.StudentLeaderboardsResponse;
import com.readnest.gamification.service.GamificationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student")
@PreAuthorize("hasRole('STUDENT')")
public class StudentGamificationController {
    private final GamificationService gamificationService;

    public StudentGamificationController(GamificationService gamificationService) {
        this.gamificationService = gamificationService;
    }

    @GetMapping("/badges")
    public StudentBadgesResponse badges(
            @RequestHeader(name = "Accept-Language", defaultValue = "en") String language,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return gamificationService.badges(principal.getUsername(), language);
    }

    @GetMapping("/leaderboards")
    public StudentLeaderboardsResponse leaderboards(@AuthenticationPrincipal UserDetails principal) {
        return gamificationService.studentLeaderboards(principal.getUsername());
    }
}
