-- Purpose: create the initial Readnest schema and seed supported languages.
CREATE TABLE language (
    code VARCHAR(10) PRIMARY KEY,
    name_native VARCHAR(100) NOT NULL,
    name_english VARCHAR(100) NOT NULL,
    direction VARCHAR(3) NOT NULL CHECK (direction IN ('LTR', 'RTL')),
    enabled BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO language (code, name_native, name_english, direction) VALUES
    ('en', 'English', 'English', 'LTR'),
    ('hi', 'हिन्दी', 'Hindi', 'LTR'),
    ('es', 'Español', 'Spanish', 'LTR'),
    ('fr', 'Français', 'French', 'LTR'),
    ('ar', 'العربية', 'Arabic', 'RTL'),
    ('ta', 'தமிழ்', 'Tamil', 'LTR');

CREATE TABLE app_user (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(320) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('STUDENT', 'TEACHER', 'ADMIN')),
    preferred_language_code VARCHAR(10) NOT NULL DEFAULT 'en' REFERENCES language(code),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE refresh_token (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_refresh_token_user ON refresh_token(user_id);

CREATE TABLE book (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE book_edition (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    book_id UUID NOT NULL REFERENCES book(id) ON DELETE CASCADE,
    language_code VARCHAR(10) NOT NULL REFERENCES language(code),
    title VARCHAR(240) NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    cover_url TEXT,
    reading_level VARCHAR(40),
    page_count INTEGER NOT NULL DEFAULT 0 CHECK (page_count >= 0),
    license VARCHAR(120) NOT NULL,
    source_url TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'PUBLISHED')),
    search_vector TSVECTOR,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (book_id, language_code)
);
CREATE INDEX idx_book_edition_language_status ON book_edition(language_code, status);
CREATE INDEX idx_book_edition_search ON book_edition USING GIN(search_vector);

CREATE TABLE book_page (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    edition_id UUID NOT NULL REFERENCES book_edition(id) ON DELETE CASCADE,
    page_number INTEGER NOT NULL CHECK (page_number > 0),
    text_content TEXT NOT NULL DEFAULT '',
    image_url TEXT,
    audio_url TEXT,
    UNIQUE (edition_id, page_number)
);

CREATE TABLE genre (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(80) NOT NULL UNIQUE
);

CREATE TABLE genre_translation (
    genre_id UUID NOT NULL REFERENCES genre(id) ON DELETE CASCADE,
    language_code VARCHAR(10) NOT NULL REFERENCES language(code),
    name VARCHAR(120) NOT NULL,
    PRIMARY KEY (genre_id, language_code)
);

CREATE TABLE book_genre (
    book_id UUID NOT NULL REFERENCES book(id) ON DELETE CASCADE,
    genre_id UUID NOT NULL REFERENCES genre(id) ON DELETE CASCADE,
    PRIMARY KEY (book_id, genre_id)
);

CREATE TABLE school_class (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    teacher_id UUID NOT NULL REFERENCES app_user(id),
    name VARCHAR(160) NOT NULL,
    join_code VARCHAR(16) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE class_membership (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    class_id UUID NOT NULL REFERENCES school_class(id) ON DELETE CASCADE,
    student_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (class_id, student_id)
);

CREATE TABLE assignment (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    class_id UUID NOT NULL REFERENCES school_class(id) ON DELETE CASCADE,
    teacher_id UUID NOT NULL REFERENCES app_user(id),
    edition_id UUID NOT NULL REFERENCES book_edition(id),
    due_date DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE reading_progress (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    book_id UUID NOT NULL REFERENCES book(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED'
        CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED')),
    last_page INTEGER NOT NULL DEFAULT 0 CHECK (last_page >= 0),
    seconds_spent BIGINT NOT NULL DEFAULT 0 CHECK (seconds_spent >= 0),
    completed_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (student_id, book_id)
);

CREATE TABLE reading_session (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    edition_id UUID NOT NULL REFERENCES book_edition(id),
    started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ended_at TIMESTAMPTZ,
    pages_read INTEGER NOT NULL DEFAULT 0 CHECK (pages_read >= 0)
);
CREATE INDEX idx_reading_session_student_started ON reading_session(student_id, started_at);

CREATE TABLE quiz (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    book_id UUID NOT NULL REFERENCES book(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE quiz_question (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    quiz_id UUID NOT NULL REFERENCES quiz(id) ON DELETE CASCADE,
    translation_key UUID NOT NULL,
    language_code VARCHAR(10) NOT NULL REFERENCES language(code),
    question_text TEXT NOT NULL,
    options JSONB NOT NULL,
    correct_option_index INTEGER NOT NULL CHECK (correct_option_index >= 0),
    explanation TEXT NOT NULL DEFAULT '',
    sort_order INTEGER NOT NULL,
    UNIQUE (quiz_id, translation_key, language_code),
    UNIQUE (quiz_id, language_code, sort_order)
);

CREATE TABLE quiz_attempt (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    quiz_id UUID NOT NULL REFERENCES quiz(id) ON DELETE CASCADE,
    student_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    score NUMERIC(5, 2) NOT NULL DEFAULT 0 CHECK (score >= 0 AND score <= 100),
    started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ
);

CREATE TABLE badge (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(80) NOT NULL UNIQUE
);

CREATE TABLE badge_translation (
    badge_id UUID NOT NULL REFERENCES badge(id) ON DELETE CASCADE,
    language_code VARCHAR(10) NOT NULL REFERENCES language(code),
    name VARCHAR(120) NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    PRIMARY KEY (badge_id, language_code)
);

CREATE TABLE user_badge (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    badge_id UUID NOT NULL REFERENCES badge(id) ON DELETE CASCADE,
    awarded_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, badge_id)
);

CREATE TABLE reading_streak (
    user_id UUID PRIMARY KEY REFERENCES app_user(id) ON DELETE CASCADE,
    current_days INTEGER NOT NULL DEFAULT 0 CHECK (current_days >= 0),
    longest_days INTEGER NOT NULL DEFAULT 0 CHECK (longest_days >= 0),
    last_read_date DATE
);
