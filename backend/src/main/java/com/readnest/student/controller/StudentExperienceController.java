package com.readnest.student.controller;

import com.readnest.student.dto.ReadingHeartbeatRequest;
import com.readnest.student.dto.ReadingProgressResponse;
import com.readnest.student.dto.ReadingSessionResponse;
import com.readnest.student.dto.StartReadingSessionRequest;
import com.readnest.student.dto.StudentAssignmentResponse;
import com.readnest.student.dto.StudentHomeResponse;
import com.readnest.student.service.StudentExperienceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/student")
@PreAuthorize("hasRole('STUDENT')")
public class StudentExperienceController {
    private final StudentExperienceService studentExperienceService;

    public StudentExperienceController(StudentExperienceService studentExperienceService) {
        this.studentExperienceService = studentExperienceService;
    }

    @GetMapping("/home")
    public StudentHomeResponse home(@AuthenticationPrincipal UserDetails principal) {
        return studentExperienceService.home(principal.getUsername());
    }

    @GetMapping("/assignments")
    public List<StudentAssignmentResponse> assignments(@AuthenticationPrincipal UserDetails principal) {
        return studentExperienceService.assignments(principal.getUsername());
    }

    @GetMapping("/progress/{bookId}")
    public ReadingProgressResponse progress(
            @PathVariable UUID bookId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return studentExperienceService.progress(bookId, principal.getUsername());
    }

    @PostMapping("/reading-sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public ReadingSessionResponse startSession(
            @Valid @RequestBody StartReadingSessionRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return studentExperienceService.startSession(request, principal.getUsername());
    }

    @PutMapping("/reading-sessions/{sessionId}/heartbeat")
    public ReadingSessionResponse heartbeat(
            @PathVariable UUID sessionId,
            @Valid @RequestBody ReadingHeartbeatRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return studentExperienceService.heartbeat(sessionId, request, principal.getUsername());
    }

    @PostMapping("/reading-sessions/{sessionId}/end")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void endSession(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        studentExperienceService.endSession(sessionId, principal.getUsername());
    }
}
