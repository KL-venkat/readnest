package com.readnest.quiz.controller;

import com.readnest.quiz.dto.StartQuizAttemptRequest;
import com.readnest.quiz.dto.StudentQuizCatalogItemResponse;
import com.readnest.quiz.dto.StudentQuizAttemptResponse;
import com.readnest.quiz.dto.StudentQuizResponse;
import com.readnest.quiz.dto.SubmitQuizAttemptRequest;
import com.readnest.quiz.service.QuizService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/student")
@PreAuthorize("hasRole('STUDENT')")
public class StudentQuizController {
    private final QuizService quizService;

    public StudentQuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    @GetMapping("/quizzes")
    public List<StudentQuizCatalogItemResponse> quizzes(
            @RequestHeader(name = "Accept-Language", defaultValue = "en") String language,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return quizService.studentQuizCatalog(language, principal.getUsername());
    }

    @GetMapping("/quizzes/books/{bookId}")
    public StudentQuizResponse quizForBook(
            @PathVariable UUID bookId,
            @RequestParam(required = false) UUID assignmentId,
            @RequestHeader(name = "Accept-Language", defaultValue = "en") String language,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return quizService.studentQuizForBook(bookId, assignmentId, language, principal.getUsername());
    }

    @PostMapping("/quizzes/{quizId}/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    public StudentQuizAttemptResponse startAttempt(
            @PathVariable UUID quizId,
            @Valid @RequestBody StartQuizAttemptRequest request,
            @RequestHeader(name = "Accept-Language", defaultValue = "en") String language,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return quizService.startAttempt(quizId, request, language, principal.getUsername());
    }

    @GetMapping("/quiz-attempts/{attemptId}")
    public StudentQuizAttemptResponse attempt(
            @PathVariable UUID attemptId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return quizService.attempt(attemptId, principal.getUsername());
    }

    @PostMapping("/quiz-attempts/{attemptId}/submit")
    public StudentQuizAttemptResponse submitAttempt(
            @PathVariable UUID attemptId,
            @Valid @RequestBody SubmitQuizAttemptRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return quizService.submitAttempt(attemptId, request, principal.getUsername());
    }
}
