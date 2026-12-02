// Purpose: identify a localized badge label.
package com.readnest.gamification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.UUID;

@Embeddable
@Data
@NoArgsConstructor
public class BadgeTranslationId implements Serializable {
    @Column(name = "badge_id")
    private UUID badgeId;

    @Column(name = "language_code", length = 10)
    private String languageCode;
}
