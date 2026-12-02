// Purpose: identify a book-to-genre association.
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
public class BookGenreId implements Serializable {
    @Column(name = "book_id")
    private UUID bookId;

    @Column(name = "genre_id")
    private UUID genreId;
}
