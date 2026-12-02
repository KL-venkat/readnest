// Purpose: identify a localized genre label.
package com.readnest.book.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.UUID;

@Embeddable
@Data
@NoArgsConstructor
public class GenreTranslationId implements Serializable {
    @Column(name = "genre_id")
    private UUID genreId;

    @Column(name = "language_code", length = 10)
    private String languageCode;
}
