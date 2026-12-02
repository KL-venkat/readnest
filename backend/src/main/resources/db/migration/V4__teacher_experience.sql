-- Purpose: add teacher class lifecycle, targeted assignments, and daily reading reports.
ALTER TABLE school_class
    ADD COLUMN archived_at TIMESTAMPTZ;

ALTER TABLE assignment
    ADD COLUMN note TEXT;

CREATE TABLE assignment_student (
    assignment_id UUID NOT NULL REFERENCES assignment(id) ON DELETE CASCADE,
    student_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    PRIMARY KEY (assignment_id, student_id)
);

CREATE TABLE reading_activity (
    session_id UUID NOT NULL REFERENCES reading_session(id) ON DELETE CASCADE,
    student_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    book_id UUID NOT NULL REFERENCES book(id) ON DELETE CASCADE,
    activity_date DATE NOT NULL,
    seconds_spent INTEGER NOT NULL DEFAULT 0 CHECK (seconds_spent >= 0),
    PRIMARY KEY (session_id, activity_date)
);

CREATE INDEX idx_school_class_teacher_active
    ON school_class(teacher_id, created_at DESC)
    WHERE archived_at IS NULL;
CREATE INDEX idx_assignment_student_student
    ON assignment_student(student_id, assignment_id);
CREATE INDEX idx_reading_activity_date_student
    ON reading_activity(activity_date, student_id);
CREATE INDEX idx_reading_activity_student_date
    ON reading_activity(student_id, activity_date DESC);
