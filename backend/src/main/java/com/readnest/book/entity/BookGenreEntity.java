// Purpose: map the many-to-many association between books and genres.
package com.readnest.book.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "book_genre")
@Getter
@Setter
@NoArgsConstructor
public class BookGenreEntity {
    @EmbeddedId
    private BookGenreId id;
}
