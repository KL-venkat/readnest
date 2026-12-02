// Purpose: map the translated display name for a book genre.
package com.readnest.book.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "genre_translation")
@Getter
@Setter
@NoArgsConstructor
public class GenreTranslationEntity {
    @EmbeddedId
    private GenreTranslationId id;

    @Column(nullable = false, length = 120)
    private String name;
}
