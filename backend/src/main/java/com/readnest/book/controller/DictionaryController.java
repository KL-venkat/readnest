package com.readnest.book.controller;

import com.readnest.book.dto.DictionaryLookupResponse;
import com.readnest.book.service.DictionaryService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dictionary")
@Validated
public class DictionaryController {
    private final DictionaryService dictionaryService;

    public DictionaryController(DictionaryService dictionaryService) {
        this.dictionaryService = dictionaryService;
    }

    @GetMapping("/lookup")
    public DictionaryLookupResponse lookup(
            @RequestParam @NotBlank @Size(max = 100) String word,
            @RequestParam @Pattern(regexp = "en|hi|es|fr|ar|ta") String lang,
            Authentication authentication
    ) {
        return dictionaryService.lookup(word, lang, authentication.getName());
    }
}
