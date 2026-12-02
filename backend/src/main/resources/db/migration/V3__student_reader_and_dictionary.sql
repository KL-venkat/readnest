-- Purpose: index student reading/assignment lookups and seed a small offline dictionary.
CREATE INDEX idx_reading_progress_student_status_updated
    ON reading_progress(student_id, status, updated_at DESC);
CREATE INDEX idx_class_membership_student_class
    ON class_membership(student_id, class_id);
CREATE INDEX idx_assignment_due_date
    ON assignment(due_date);
ALTER TABLE reading_session ADD COLUMN last_heartbeat_at TIMESTAMPTZ;

CREATE TABLE dictionary_entry (
    language_code VARCHAR(10) NOT NULL REFERENCES language(code),
    word VARCHAR(100) NOT NULL,
    definition TEXT NOT NULL,
    PRIMARY KEY (language_code, word)
);
CREATE UNIQUE INDEX idx_dictionary_entry_normalized_word
    ON dictionary_entry(language_code, LOWER(word));

INSERT INTO dictionary_entry(language_code, word, definition) VALUES
    ('en', 'book', 'A set of written or printed pages bound together.'),
    ('en', 'story', 'An account of real or imagined events.'),
    ('en', 'seed', 'The part of a plant from which a new plant can grow.'),
    ('en', 'river', 'A natural stream of water that flows across land.'),
    ('en', 'garden', 'A place where flowers, vegetables, or other plants are grown.'),
    ('en', 'wind', 'Moving air, especially when it is strong enough to feel.'),
    ('hi', 'पुस्तक', 'पढ़ने के लिए लिखे या छपे पन्नों का संग्रह।'),
    ('hi', 'कहानी', 'घटनाओं का वास्तविक या कल्पित वर्णन।'),
    ('hi', 'बीज', 'पौधे का वह भाग जिससे नया पौधा उग सकता है।'),
    ('hi', 'नदी', 'भूमि पर बहने वाली प्राकृतिक जलधारा।'),
    ('hi', 'बगीचा', 'वह स्थान जहाँ फूल, सब्ज़ियाँ या अन्य पौधे उगाए जाते हैं।'),
    ('hi', 'हवा', 'चलती हुई वायु, विशेषकर जिसे महसूस किया जा सके।'),
    ('es', 'libro', 'Conjunto de páginas escritas o impresas y encuadernadas.'),
    ('es', 'historia', 'Relato de hechos reales o imaginarios.'),
    ('es', 'semilla', 'Parte de una planta de la que puede nacer otra planta.'),
    ('es', 'río', 'Corriente natural de agua que fluye por la tierra.'),
    ('es', 'jardín', 'Lugar donde se cultivan flores, verduras u otras plantas.'),
    ('es', 'viento', 'Aire en movimiento, especialmente cuando se puede sentir.'),
    ('fr', 'livre', 'Ensemble de pages écrites ou imprimées et reliées.'),
    ('fr', 'histoire', 'Récit d’événements réels ou imaginaires.'),
    ('fr', 'graine', 'Partie d’une plante qui peut en faire pousser une nouvelle.'),
    ('fr', 'rivière', 'Cours d’eau naturel qui s’écoule à travers les terres.'),
    ('fr', 'jardin', 'Lieu où poussent des fleurs, des légumes ou d’autres plantes.'),
    ('fr', 'vent', 'Air en mouvement, surtout lorsqu’on peut le sentir.'),
    ('ar', 'كتاب', 'مجموعة من الصفحات المكتوبة أو المطبوعة والمجلدة.'),
    ('ar', 'قصة', 'رواية أحداث حقيقية أو متخيلة.'),
    ('ar', 'بذرة', 'جزء من النبات يمكن أن ينمو ليصبح نباتًا جديدًا.'),
    ('ar', 'نهر', 'مجرى طبيعي للمياه يجري عبر اليابسة.'),
    ('ar', 'حديقة', 'مكان تُزرع فيه الأزهار أو الخضروات أو النباتات الأخرى.'),
    ('ar', 'ريح', 'هواء متحرك، ولا سيما ما يمكن الشعور به.'),
    ('ta', 'புத்தகம்', 'எழுதப்பட்ட அல்லது அச்சிடப்பட்ட பக்கங்களை ஒன்றாக இணைத்த தொகுப்பு.'),
    ('ta', 'கதை', 'உண்மையான அல்லது கற்பனையான நிகழ்வுகளின் விவரிப்பு.'),
    ('ta', 'விதை', 'புதிய செடியாக வளரக்கூடிய தாவரத்தின் பகுதி.'),
    ('ta', 'ஆறு', 'நிலத்தின் வழியாகப் பாயும் இயற்கையான நீரோடை.'),
    ('ta', 'தோட்டம்', 'மலர்கள், காய்கறிகள் அல்லது பிற தாவரங்கள் வளர்க்கப்படும் இடம்.'),
    ('ta', 'காற்று', 'நகரும் வளிமண்டலக் காற்று, குறிப்பாக உணரக்கூடிய அளவில் வீசுவது.');
