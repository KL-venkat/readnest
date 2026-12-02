package com.readnest.student.controller;

import com.readnest.teacher.dto.JoinClassRequest;
import com.readnest.teacher.dto.StudentClassJoinResponse;
import com.readnest.teacher.service.TeacherExperienceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/classes")
@PreAuthorize("hasRole('STUDENT')")
public class StudentClassController {
    private final TeacherExperienceService teacherExperienceService;

    public StudentClassController(TeacherExperienceService teacherExperienceService) {
        this.teacherExperienceService = teacherExperienceService;
    }

    @PostMapping("/join")
    @ResponseStatus(HttpStatus.CREATED)
    public StudentClassJoinResponse joinClass(
            @Valid @RequestBody JoinClassRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.joinClass(request, principal.getUsername());
    }
}
