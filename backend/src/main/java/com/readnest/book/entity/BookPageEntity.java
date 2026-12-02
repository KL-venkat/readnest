// Purpose: map the content and media for a page in an edition.
package com.readnest.book.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "book_page")
@Getter
@Setter
@NoArgsConstructor
public class BookPageEntity {
    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "edition_id", nullable = false)
    private UUID editionId;

    @Column(name = "page_number", nullable = false)
    private int pageNumber;

    @Column(name = "text_content", nullable = false, columnDefinition = "text")
    private String textContent = "";

    @Column(name = "image_url", columnDefinition = "text")
    private String imageUrl;

    @Column(name = "audio_url", columnDefinition = "text")
    private String audioUrl;
}
