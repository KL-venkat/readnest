package com.readnest.quiz.controller;

import com.readnest.admin.service.AdminAuditService;
import com.readnest.quiz.dto.QuizEditorResponse;
import com.readnest.quiz.dto.QuizWriteRequest;
import com.readnest.quiz.service.QuizService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/quizzes")
@PreAuthorize("hasRole('ADMIN')")
public class AdminQuizController {
    private final QuizService quizService;
    private final AdminAuditService auditService;

    public AdminQuizController(QuizService quizService, AdminAuditService auditService) {
        this.quizService = quizService;
        this.auditService = auditService;
    }

    @GetMapping
    public List<QuizEditorResponse> quizzes(@AuthenticationPrincipal UserDetails principal) {
        return quizService.adminQuizzes(principal.getUsername());
    }

    @GetMapping("/{quizId}")
    public QuizEditorResponse quiz(
            @PathVariable UUID quizId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return quizService.adminQuiz(quizId, principal.getUsername());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public QuizEditorResponse createQuiz(
            @Valid @RequestBody QuizWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        QuizEditorResponse created = quizService.createAdminQuiz(request, principal.getUsername());
        auditService.record(principal.getUsername(), "QUIZ_CREATED", "QUIZ", created.quizId().toString(),
                Map.of("bookId", created.bookId().toString()));
        return created;
    }

    @PutMapping("/{quizId}")
    @Transactional
    public QuizEditorResponse updateQuiz(
            @PathVariable UUID quizId,
            @Valid @RequestBody QuizWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        QuizEditorResponse updated = quizService.updateAdminQuiz(quizId, request, principal.getUsername());
        auditService.record(principal.getUsername(), "QUIZ_UPDATED", "QUIZ", quizId.toString(),
                Map.of("bookId", updated.bookId().toString()));
        return updated;
    }

    @DeleteMapping("/{quizId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteQuiz(
            @PathVariable UUID quizId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        quizService.deleteAdminQuiz(quizId, principal.getUsername());
        auditService.record(principal.getUsername(), "QUIZ_DELETED", "QUIZ", quizId.toString(), Map.of());
    }
}
