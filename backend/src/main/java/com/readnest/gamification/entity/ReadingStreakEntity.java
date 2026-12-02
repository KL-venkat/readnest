// Purpose: map a user's current and longest reading streak.
package com.readnest.gamification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "reading_streak")
@Getter
@Setter
@NoArgsConstructor
public class ReadingStreakEntity {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "current_days", nullable = false)
    private int currentDays;

    @Column(name = "longest_days", nullable = false)
    private int longestDays;

    @Column(name = "last_read_date")
    private LocalDate lastReadDate;
}
