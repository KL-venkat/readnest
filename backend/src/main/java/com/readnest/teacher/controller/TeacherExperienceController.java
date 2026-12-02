package com.readnest.teacher.controller;

import com.readnest.teacher.dto.AddStudentRequest;
import com.readnest.teacher.dto.AssignmentCompletionResponse;
import com.readnest.teacher.dto.AssignmentWriteRequest;
import com.readnest.teacher.dto.ClassStudentResponse;
import com.readnest.teacher.dto.ClassWriteRequest;
import com.readnest.teacher.dto.ReadingLevelDistributionResponse;
import com.readnest.teacher.dto.ReadingTimeReportResponse;
import com.readnest.teacher.dto.TeacherAssignmentResponse;
import com.readnest.teacher.dto.TeacherClassDetailResponse;
import com.readnest.teacher.dto.TeacherClassResponse;
import com.readnest.teacher.dto.TeacherDashboardResponse;
import com.readnest.teacher.dto.TeacherStudentAlertResponse;
import com.readnest.teacher.dto.TeacherStudentProgressResponse;
import com.readnest.teacher.service.TeacherExperienceService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/teacher")
@PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
public class TeacherExperienceController {
    private final TeacherExperienceService teacherExperienceService;

    public TeacherExperienceController(TeacherExperienceService teacherExperienceService) {
        this.teacherExperienceService = teacherExperienceService;
    }

    @GetMapping("/dashboard")
    public TeacherDashboardResponse dashboard(@AuthenticationPrincipal UserDetails principal) {
        return teacherExperienceService.dashboard(principal.getUsername());
    }

    @GetMapping("/classes")
    public List<TeacherClassResponse> classes(@AuthenticationPrincipal UserDetails principal) {
        return teacherExperienceService.classes(principal.getUsername());
    }

    @PostMapping("/classes")
    @ResponseStatus(HttpStatus.CREATED)
    public TeacherClassResponse createClass(
            @Valid @RequestBody ClassWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.createClass(request, principal.getUsername());
    }

    @GetMapping("/classes/{classId}")
    public TeacherClassDetailResponse classDetail(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.classDetail(classId, principal.getUsername());
    }

    @PutMapping("/classes/{classId}")
    public TeacherClassResponse updateClass(
            @PathVariable UUID classId,
            @Valid @RequestBody ClassWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.updateClass(classId, request, principal.getUsername());
    }

    @PostMapping("/classes/{classId}/archive")
    public TeacherClassResponse archiveClass(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.archiveClass(classId, principal.getUsername());
    }

    @PostMapping("/classes/{classId}/join-code/regenerate")
    public TeacherClassResponse regenerateJoinCode(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.regenerateJoinCode(classId, principal.getUsername());
    }

    @PostMapping("/classes/{classId}/students")
    @ResponseStatus(HttpStatus.CREATED)
    public ClassStudentResponse addStudent(
            @PathVariable UUID classId,
            @Valid @RequestBody AddStudentRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.addStudent(classId, request, principal.getUsername());
    }

    @DeleteMapping("/classes/{classId}/students/{studentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeStudent(
            @PathVariable UUID classId,
            @PathVariable UUID studentId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        teacherExperienceService.removeStudent(classId, studentId, principal.getUsername());
    }

    @PostMapping("/classes/{classId}/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public TeacherAssignmentResponse createAssignment(
            @PathVariable UUID classId,
            @Valid @RequestBody AssignmentWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.createAssignment(classId, request, principal.getUsername());
    }

    @PutMapping("/classes/{classId}/assignments/{assignmentId}")
    public TeacherAssignmentResponse updateAssignment(
            @PathVariable UUID classId,
            @PathVariable UUID assignmentId,
            @Valid @RequestBody AssignmentWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.updateAssignment(
                classId, assignmentId, request, principal.getUsername()
        );
    }

    @DeleteMapping("/classes/{classId}/assignments/{assignmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAssignment(
            @PathVariable UUID classId,
            @PathVariable UUID assignmentId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        teacherExperienceService.deleteAssignment(classId, assignmentId, principal.getUsername());
    }

    @GetMapping("/classes/{classId}/reports/completion")
    public List<AssignmentCompletionResponse> assignmentCompletion(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.assignmentCompletion(classId, principal.getUsername());
    }

    @GetMapping("/classes/{classId}/reports/reading-time")
    public ReadingTimeReportResponse readingTime(
            @PathVariable UUID classId,
            @RequestParam(defaultValue = "7") int days,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.readingTime(classId, days, principal.getUsername());
    }

    @GetMapping("/classes/{classId}/reports/reading-levels")
    public List<ReadingLevelDistributionResponse> readingLevels(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.readingLevels(classId, principal.getUsername());
    }

    @GetMapping("/classes/{classId}/reports/alerts")
    public List<TeacherStudentAlertResponse> alerts(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.alerts(classId, principal.getUsername());
    }

    @GetMapping("/classes/{classId}/reports/progress.csv")
    public ResponseEntity<String> progressCsv(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("class-progress.csv", StandardCharsets.UTF_8).build().toString())
                .body(teacherExperienceService.progressCsv(classId, principal.getUsername()));
    }

    @GetMapping("/classes/{classId}/students/{studentId}/progress")
    public TeacherStudentProgressResponse studentProgress(
            @PathVariable UUID classId,
            @PathVariable UUID studentId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return teacherExperienceService.studentProgress(classId, studentId, principal.getUsername());
    }
}
