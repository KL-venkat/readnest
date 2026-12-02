// Purpose: map the translated name and description of a badge.
package com.readnest.gamification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "badge_translation")
@Getter
@Setter
@NoArgsConstructor
public class BadgeTranslationEntity {
    @EmbeddedId
    private BadgeTranslationId id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, columnDefinition = "text")
    private String description = "";
}
