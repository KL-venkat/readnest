-- Purpose: add translated quizzes, safe attempt snapshots, streak time zones, badges, and opt-in leaderboards.
ALTER TABLE app_user
    ADD COLUMN time_zone VARCHAR(64) NOT NULL DEFAULT 'UTC';

ALTER TABLE school_class
    ADD COLUMN leaderboard_enabled BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE assignment
    ADD COLUMN max_quiz_attempts SMALLINT NOT NULL DEFAULT 3
        CHECK (max_quiz_attempts BETWEEN 1 AND 20);

ALTER TABLE quiz
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD CONSTRAINT uq_quiz_book UNIQUE (book_id);

DROP TABLE quiz_question;

CREATE TABLE quiz_question (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    quiz_id UUID NOT NULL REFERENCES quiz(id) ON DELETE CASCADE,
    question_type VARCHAR(24) NOT NULL CHECK (question_type IN ('MULTIPLE_CHOICE', 'TRUE_FALSE')),
    correct_option_index INTEGER NOT NULL CHECK (correct_option_index >= 0),
    sort_order INTEGER NOT NULL CHECK (sort_order >= 0),
    UNIQUE (quiz_id, sort_order)
);

CREATE TABLE quiz_question_translation (
    question_id UUID NOT NULL REFERENCES quiz_question(id) ON DELETE CASCADE,
    language_code VARCHAR(10) NOT NULL REFERENCES language(code),
    question_text TEXT NOT NULL,
    explanation TEXT NOT NULL,
    options JSONB NOT NULL CHECK (
        jsonb_typeof(options) = 'array' AND jsonb_array_length(options) >= 2
    ),
    PRIMARY KEY (question_id, language_code)
);

ALTER TABLE quiz_attempt
    ADD COLUMN assignment_id UUID REFERENCES assignment(id) ON DELETE SET NULL,
    ADD COLUMN language_used VARCHAR(10) NOT NULL DEFAULT 'en' REFERENCES language(code),
    ADD COLUMN time_taken_seconds INTEGER CHECK (time_taken_seconds >= 0);

CREATE TABLE quiz_attempt_question (
    attempt_id UUID NOT NULL REFERENCES quiz_attempt(id) ON DELETE CASCADE,
    question_id UUID NOT NULL,
    question_type VARCHAR(24) NOT NULL CHECK (question_type IN ('MULTIPLE_CHOICE', 'TRUE_FALSE')),
    question_text TEXT NOT NULL,
    explanation TEXT NOT NULL,
    options JSONB NOT NULL CHECK (jsonb_typeof(options) = 'array'),
    correct_option_index INTEGER NOT NULL CHECK (correct_option_index >= 0),
    sort_order INTEGER NOT NULL,
    PRIMARY KEY (attempt_id, question_id)
);

CREATE TABLE quiz_attempt_answer (
    attempt_id UUID NOT NULL,
    question_id UUID NOT NULL,
    selected_option_index SMALLINT NOT NULL CHECK (selected_option_index >= 0),
    is_correct BOOLEAN NOT NULL,
    PRIMARY KEY (attempt_id, question_id),
    FOREIGN KEY (attempt_id, question_id)
        REFERENCES quiz_attempt_question(attempt_id, question_id) ON DELETE CASCADE
);

CREATE INDEX idx_quiz_attempt_student_completed
    ON quiz_attempt(student_id, completed_at DESC);
CREATE INDEX idx_quiz_attempt_assignment_student
    ON quiz_attempt(assignment_id, student_id);
CREATE INDEX idx_quiz_question_quiz_order
    ON quiz_question(quiz_id, sort_order);

INSERT INTO quiz(id, book_id)
SELECT md5('readnest:quiz:' || story.slug)::uuid,
       md5('readnest:book:' || story.slug)::uuid
FROM (VALUES ('lantern-hill'), ('cloud-for-nila'), ('seed-long-walk'), ('moon-bell')) AS story(slug);

INSERT INTO quiz_question(id, quiz_id, question_type, correct_option_index, sort_order)
SELECT md5('readnest:quiz-question:' || question.slug || ':' || question.sort_order)::uuid,
       md5('readnest:quiz:' || question.slug)::uuid,
       question.question_type,
       question.correct_option_index,
       question.sort_order
FROM (VALUES
    ('lantern-hill', 'MULTIPLE_CHOICE', 0, 0),
    ('lantern-hill', 'TRUE_FALSE', 0, 1),
    ('cloud-for-nila', 'MULTIPLE_CHOICE', 0, 0),
    ('cloud-for-nila', 'TRUE_FALSE', 0, 1),
    ('seed-long-walk', 'MULTIPLE_CHOICE', 0, 0),
    ('seed-long-walk', 'TRUE_FALSE', 0, 1),
    ('moon-bell', 'MULTIPLE_CHOICE', 0, 0),
    ('moon-bell', 'TRUE_FALSE', 0, 1)
) AS question(slug, question_type, correct_option_index, sort_order);

INSERT INTO quiz_question_translation(question_id, language_code, question_text, explanation, options)
SELECT md5('readnest:quiz-question:' || translation.slug || ':' || translation.sort_order)::uuid,
       translation.language_code,
       translation.question_text,
       translation.explanation,
       translation.options::jsonb
FROM (VALUES
    ('lantern-hill', 0, 'en', 'Who finds the lantern on the hill?', 'Mira finds the lantern beside the hill path.', '["Mira","Nila","Sami"]'),
    ('lantern-hill', 0, 'es', '¿Quién encuentra la linterna en la colina?', 'Mira encuentra la linterna junto al sendero de la colina.', '["Mira","Nila","Sami"]'),
    ('lantern-hill', 0, 'fr', 'Qui trouve la lanterne sur la colline ?', 'Mira trouve la lanterne près du sentier de la colline.', '["Mira","Nila","Sami"]'),
    ('lantern-hill', 1, 'en', 'The lantern helps a lost neighbor find the way.', 'Its warm light guides the lost neighbor home.', '["True","False"]'),
    ('lantern-hill', 1, 'es', 'La linterna ayuda a un vecino perdido a encontrar el camino.', 'Su luz cálida guía al vecino perdido hasta su casa.', '["Verdadero","Falso"]'),
    ('lantern-hill', 1, 'fr', 'La lanterne aide un voisin égaré à retrouver son chemin.', 'Sa lumière chaleureuse guide le voisin jusqu’à chez lui.', '["Vrai","Faux"]'),
    ('cloud-for-nila', 0, 'en', 'Who receives the cloud card?', 'Nila draws the cloud for her friend Arun.', '["Arun","Mira","Taro"]'),
    ('cloud-for-nila', 0, 'es', '¿Quién recibe la tarjeta con la nube?', 'Nila dibuja la nube para su amigo Arun.', '["Arun","Mira","Taro"]'),
    ('cloud-for-nila', 0, 'fr', 'Qui reçoit la carte avec le nuage ?', 'Nila dessine le nuage pour son ami Arun.', '["Arun","Mira","Taro"]'),
    ('cloud-for-nila', 1, 'en', 'A green bean grows by the sunny window.', 'The bean grows after the friends plant it by the window.', '["True","False"]'),
    ('cloud-for-nila', 1, 'es', 'Un frijol verde crece junto a la ventana soleada.', 'El frijol crece después de que los amigos lo plantan junto a la ventana.', '["Verdadero","Falso"]'),
    ('cloud-for-nila', 1, 'fr', 'Un haricot vert pousse près de la fenêtre ensoleillée.', 'Le haricot pousse après que les amis l’ont planté près de la fenêtre.', '["Vrai","Faux"]'),
    ('seed-long-walk', 0, 'en', 'What carries the small seed?', 'The little seed rides on the wind.', '["The wind","The river","A bird"]'),
    ('seed-long-walk', 0, 'es', '¿Qué lleva a la pequeña semilla?', 'La pequeña semilla viaja con el viento.', '["El viento","El río","Un pájaro"]'),
    ('seed-long-walk', 0, 'fr', 'Qu’est-ce qui emporte la petite graine ?', 'La petite graine voyage dans le vent.', '["Le vent","La rivière","Un oiseau"]'),
    ('seed-long-walk', 1, 'en', 'In spring, the seed opens two leaves.', 'The seed opens two bright leaves when spring arrives.', '["True","False"]'),
    ('seed-long-walk', 1, 'es', 'En primavera, la semilla abre dos hojas.', 'La semilla abre dos hojas verdes cuando llega la primavera.', '["Verdadero","Falso"]'),
    ('seed-long-walk', 1, 'fr', 'Au printemps, la graine ouvre deux feuilles.', 'La graine ouvre deux feuilles vertes à l’arrivée du printemps.', '["Vrai","Faux"]'),
    ('moon-bell', 0, 'en', 'What does the moon bell say to the towns?', 'The moon wishes good night to every sleepy town.', '["Good night","Wake up","Come outside"]'),
    ('moon-bell', 0, 'es', '¿Qué les dice la campana de la luna a los pueblos?', 'La luna da las buenas noches a cada pueblo dormido.', '["Buenas noches","Despierten","Salgan"]'),
    ('moon-bell', 0, 'fr', 'Que dit la cloche de la lune aux villages ?', 'La lune souhaite bonne nuit à chaque village endormi.', '["Bonne nuit","Réveillez-vous","Sortez"]'),
    ('moon-bell', 1, 'en', 'Mira listens carefully to the bell.', 'Mira listens and discovers what the bell means.', '["True","False"]'),
    ('moon-bell', 1, 'es', 'Mira escucha atentamente la campana.', 'Mira escucha y descubre lo que significa la campana.', '["Verdadero","Falso"]'),
    ('moon-bell', 1, 'fr', 'Mira écoute attentivement la cloche.', 'Mira écoute et découvre ce que signifie la cloche.', '["Vrai","Faux"]')
) AS translation(slug, sort_order, language_code, question_text, explanation, options);

INSERT INTO badge(id, code) VALUES
    (md5('readnest:badge:first-book')::uuid, 'FIRST_BOOK'),
    (md5('readnest:badge:seven-day-streak')::uuid, 'SEVEN_DAY_STREAK'),
    (md5('readnest:badge:quiz-master')::uuid, 'QUIZ_MASTER'),
    (md5('readnest:badge:polyglot')::uuid, 'POLYGLOT');

INSERT INTO badge_translation(badge_id, language_code, name, description)
SELECT md5('readnest:badge:' || translation.badge_slug)::uuid,
       translation.language_code,
       translation.name,
       translation.description
FROM (VALUES
    ('first-book', 'en', 'First Book', 'Finish your first book.'),
    ('first-book', 'hi', 'पहली किताब', 'अपनी पहली किताब पूरी करें।'),
    ('first-book', 'es', 'Primer libro', 'Termina tu primer libro.'),
    ('first-book', 'fr', 'Premier livre', 'Terminez votre premier livre.'),
    ('first-book', 'ar', 'أول كتاب', 'أكمل كتابك الأول.'),
    ('first-book', 'ta', 'முதல் புத்தகம்', 'உங்கள் முதல் புத்தகத்தை முடிக்கவும்.'),
    ('seven-day-streak', 'en', '7-Day Streak', 'Read for at least five minutes a day for seven days in a row.'),
    ('seven-day-streak', 'hi', '7-दिन की पढ़ने की लय', 'लगातार सात दिनों तक हर दिन कम से कम पाँच मिनट पढ़ें।'),
    ('seven-day-streak', 'es', 'Racha de 7 días', 'Lee al menos cinco minutos al día durante siete días seguidos.'),
    ('seven-day-streak', 'fr', 'Série de 7 jours', 'Lisez au moins cinq minutes par jour pendant sept jours consécutifs.'),
    ('seven-day-streak', 'ar', 'سلسلة 7 أيام', 'اقرأ خمس دقائق على الأقل يوميًا لمدة سبعة أيام متتالية.'),
    ('seven-day-streak', 'ta', '7 நாள் தொடர்', 'தொடர்ந்து ஏழு நாட்கள் தினமும் குறைந்தது ஐந்து நிமிடங்கள் படிக்கவும்.'),
    ('quiz-master', 'en', 'Quiz Master', 'Earn a score of at least 80% on five quizzes.'),
    ('quiz-master', 'hi', 'क्विज़ मास्टर', 'पाँच क्विज़ में कम से कम 80% अंक प्राप्त करें।'),
    ('quiz-master', 'es', 'Maestro de los cuestionarios', 'Obtén al menos un 80 % en cinco cuestionarios.'),
    ('quiz-master', 'fr', 'As des quiz', 'Obtenez au moins 80 % à cinq quiz.'),
    ('quiz-master', 'ar', 'خبير الاختبارات', 'احصل على 80٪ على الأقل في خمسة اختبارات.'),
    ('quiz-master', 'ta', 'வினாடி வினா வல்லுநர்', 'ஐந்து வினாடி வினாக்களில் குறைந்தது 80% மதிப்பெண் பெறுங்கள்.'),
    ('polyglot', 'en', 'Polyglot', 'Read books in three different languages.'),
    ('polyglot', 'hi', 'बहुभाषी पाठक', 'तीन अलग-अलग भाषाओं में किताबें पढ़ें।'),
    ('polyglot', 'es', 'Políglota', 'Lee libros en tres idiomas diferentes.'),
    ('polyglot', 'fr', 'Polyglotte', 'Lisez des livres dans trois langues différentes.'),
    ('polyglot', 'ar', 'متعدد اللغات', 'اقرأ كتبًا بثلاث لغات مختلفة.'),
    ('polyglot', 'ta', 'பன்மொழி வாசகர்', 'மூன்று வெவ்வேறு மொழிகளில் புத்தகங்களைப் படிக்கவும்.')
) AS translation(badge_slug, language_code, name, description);
