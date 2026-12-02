package com.readnest.quiz.controller;

import com.readnest.quiz.dto.QuizEditorResponse;
import com.readnest.quiz.dto.QuizWriteRequest;
import com.readnest.quiz.dto.TeacherQuizResultResponse;
import com.readnest.quiz.service.QuizService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/teacher/classes/{classId}")
@PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
public class TeacherQuizController {
    private final QuizService quizService;

    public TeacherQuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    @GetMapping("/quizzes")
    public QuizEditorResponse quizEditor(
            @PathVariable UUID classId,
            @RequestParam UUID bookId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return quizService.teacherEditor(classId, bookId, principal.getUsername());
    }

    @PostMapping("/quizzes")
    @ResponseStatus(HttpStatus.CREATED)
    public QuizEditorResponse createQuiz(
            @PathVariable UUID classId,
            @Valid @RequestBody QuizWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return quizService.createTeacherQuiz(classId, request, principal.getUsername());
    }

    @PutMapping("/quizzes/{quizId}")
    public QuizEditorResponse updateQuiz(
            @PathVariable UUID classId,
            @PathVariable UUID quizId,
            @Valid @RequestBody QuizWriteRequest request,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return quizService.updateTeacherQuiz(classId, quizId, request, principal.getUsername());
    }

    @GetMapping("/quiz-results")
    public List<TeacherQuizResultResponse> classResults(
            @PathVariable UUID classId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return quizService.classResults(classId, principal.getUsername());
    }
}
