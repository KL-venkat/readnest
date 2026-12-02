// Purpose: map per-student completion and time-spent totals.
package com.readnest.progress.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reading_progress")
@Getter
@Setter
@NoArgsConstructor
public class ReadingProgressEntity {
    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "book_id", nullable = false)
    private UUID bookId;

    @Column(nullable = false, length = 20)
    private String status = "NOT_STARTED";

    @Column(name = "last_page", nullable = false)
    private int lastPage;

    @Column(name = "seconds_spent", nullable = false)
    private long secondsSpent;

    @Column(name = "completed_at")
    private Instant completedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
