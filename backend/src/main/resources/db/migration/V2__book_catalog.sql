-- Purpose: add multilingual book search and legally usable original Readnest stories.
CREATE FUNCTION readnest_text_config(language_code TEXT)
RETURNS REGCONFIG
LANGUAGE SQL
IMMUTABLE
PARALLEL SAFE
AS $$
    SELECT CASE LOWER(language_code)
        WHEN 'en' THEN 'english'::regconfig
        WHEN 'hi' THEN 'hindi'::regconfig
        WHEN 'es' THEN 'spanish'::regconfig
        WHEN 'fr' THEN 'french'::regconfig
        WHEN 'ar' THEN 'arabic'::regconfig
        WHEN 'ta' THEN 'tamil'::regconfig
        ELSE 'simple'::regconfig
    END
$$;

CREATE FUNCTION readnest_refresh_edition_search(target_edition_id UUID)
RETURNS VOID
LANGUAGE SQL
AS $$
    UPDATE book_edition edition
    SET search_vector =
        SETWEIGHT(TO_TSVECTOR(readnest_text_config(edition.language_code), COALESCE(edition.title, '')), 'A')
        || SETWEIGHT(TO_TSVECTOR(readnest_text_config(edition.language_code), COALESCE(edition.description, '')), 'B')
        || SETWEIGHT(TO_TSVECTOR(
            readnest_text_config(edition.language_code),
            COALESCE((
                SELECT STRING_AGG(page.text_content, ' ' ORDER BY page.page_number)
                FROM book_page page
                WHERE page.edition_id = edition.id
            ), '')
        ), 'C')
    WHERE edition.id = target_edition_id
$$;

CREATE FUNCTION readnest_refresh_edition_search_trigger()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF TG_TABLE_NAME = 'book_edition' THEN
        PERFORM readnest_refresh_edition_search(NEW.id);
        RETURN NEW;
    END IF;

    IF TG_OP = 'DELETE' THEN
        PERFORM readnest_refresh_edition_search(OLD.edition_id);
        RETURN OLD;
    END IF;

    PERFORM readnest_refresh_edition_search(NEW.edition_id);
    IF TG_OP = 'UPDATE' AND NEW.edition_id <> OLD.edition_id THEN
        PERFORM readnest_refresh_edition_search(OLD.edition_id);
    END IF;
    RETURN NEW;
END
$$;

CREATE TRIGGER trg_book_edition_search
AFTER INSERT OR UPDATE OF title, description, language_code ON book_edition
FOR EACH ROW EXECUTE FUNCTION readnest_refresh_edition_search_trigger();

CREATE TRIGGER trg_book_page_search
AFTER INSERT OR UPDATE OR DELETE ON book_page
FOR EACH ROW EXECUTE FUNCTION readnest_refresh_edition_search_trigger();

CREATE INDEX idx_book_edition_published_level
    ON book_edition(reading_level, book_id)
    WHERE status = 'PUBLISHED';
CREATE INDEX idx_book_genre_genre_book
    ON book_genre(genre_id, book_id);

INSERT INTO genre (id, code) VALUES
    (md5('readnest:genre:adventure')::uuid, 'adventure'),
    (md5('readnest:genre:friendship')::uuid, 'friendship'),
    (md5('readnest:genre:fantasy')::uuid, 'fantasy'),
    (md5('readnest:genre:nature')::uuid, 'nature'),
    (md5('readnest:genre:mystery')::uuid, 'mystery');

INSERT INTO genre_translation (genre_id, language_code, name)
SELECT genre.id, translation.language_code, translation.name
FROM (VALUES
    ('adventure', 'en', 'Adventure'), ('adventure', 'es', 'Aventura'), ('adventure', 'fr', 'Aventure'),
    ('adventure', 'hi', 'रोमांच'), ('adventure', 'ar', 'مغامرة'), ('adventure', 'ta', 'சாகசம்'),
    ('friendship', 'en', 'Friendship'), ('friendship', 'es', 'Amistad'), ('friendship', 'fr', 'Amitié'),
    ('friendship', 'hi', 'दोस्ती'), ('friendship', 'ar', 'صداقة'), ('friendship', 'ta', 'நட்பு'),
    ('fantasy', 'en', 'Fantasy'), ('fantasy', 'es', 'Fantasía'), ('fantasy', 'fr', 'Fantaisie'),
    ('fantasy', 'hi', 'कल्पना'), ('fantasy', 'ar', 'خيال'), ('fantasy', 'ta', 'கற்பனை'),
    ('nature', 'en', 'Nature'), ('nature', 'es', 'Naturaleza'), ('nature', 'fr', 'Nature'),
    ('nature', 'hi', 'प्रकृति'), ('nature', 'ar', 'الطبيعة'), ('nature', 'ta', 'இயற்கை'),
    ('mystery', 'en', 'Mystery'), ('mystery', 'es', 'Misterio'), ('mystery', 'fr', 'Mystère'),
    ('mystery', 'hi', 'रहस्य'), ('mystery', 'ar', 'لغز'), ('mystery', 'ta', 'மர்மம்')
) AS translation(genre_code, language_code, name)
JOIN genre ON genre.code = translation.genre_code;

INSERT INTO book (id)
SELECT md5('readnest:book:' || story.slug)::uuid
FROM (VALUES
    ('lantern-hill'), ('cloud-for-nila'), ('seed-long-walk'), ('moon-bell'),
    ('blue-kite'), ('river-library'), ('humming-garden'), ('parcel-wind')
) AS story(slug);

INSERT INTO book_genre (book_id, genre_id)
SELECT md5('readnest:book:' || story.slug)::uuid, genre.id
FROM (VALUES
    ('lantern-hill', 'adventure'), ('lantern-hill', 'mystery'),
    ('cloud-for-nila', 'friendship'), ('cloud-for-nila', 'fantasy'),
    ('seed-long-walk', 'nature'), ('seed-long-walk', 'adventure'),
    ('moon-bell', 'fantasy'), ('moon-bell', 'adventure'),
    ('blue-kite', 'mystery'), ('blue-kite', 'friendship'),
    ('river-library', 'adventure'), ('river-library', 'friendship'),
    ('humming-garden', 'nature'), ('humming-garden', 'fantasy'),
    ('parcel-wind', 'adventure'), ('parcel-wind', 'friendship')
) AS story(slug, genre_code)
JOIN genre ON genre.code = story.genre_code;

INSERT INTO book_edition (
    id, book_id, language_code, title, description, reading_level, page_count, license, source_url, status
)
SELECT
    md5('readnest:edition:' || story.slug || ':' || story.language_code)::uuid,
    md5('readnest:book:' || story.slug)::uuid,
    story.language_code,
    story.title,
    story.description,
    story.reading_level,
    1,
    'CC0-1.0',
    '/content/original/' || story.slug,
    'PUBLISHED'
FROM (VALUES
    ('lantern-hill', 'en', 'The Lantern on Maple Hill', 'At dusk, Mira finds a lantern glowing beside the hill path. She carries it home, and its warm light helps a lost neighbor find the way.', 'Beginner'),
    ('lantern-hill', 'es', 'La linterna de la colina de arces', 'Al anochecer, Mira encuentra una linterna junto al sendero de la colina. La lleva a casa, y su luz ayuda a un vecino perdido a encontrar el camino.', 'Beginner'),
    ('lantern-hill', 'fr', 'La lanterne de la colline aux érables', 'Au crépuscule, Mira trouve une lanterne près du sentier. Elle la rapporte, et sa lumière aide un voisin égaré à retrouver son chemin.', 'Beginner'),
    ('cloud-for-nila', 'en', 'A Cloud for Nila', 'Nila draws a tiny cloud on a card for her friend Arun. They plant it in a sunny window, where a green bean grows and reaches for the sky.', 'Beginner'),
    ('cloud-for-nila', 'es', 'Una nube para Nila', 'Nila dibuja una pequeña nube en una tarjeta para su amigo Arun. Juntos la plantan junto a la ventana, y un frijol verde crece buscando el cielo.', 'Beginner'),
    ('cloud-for-nila', 'fr', 'Un nuage pour Nila', 'Nila dessine un petit nuage sur une carte pour son ami Arun. Ils le plantent près de la fenêtre, et un haricot vert pousse vers le ciel.', 'Beginner'),
    ('seed-long-walk', 'en', 'The Seed’s Long Walk', 'A small seed rides the wind, rests in soft earth, and waits through the rain. In spring, it opens two bright leaves for the first time.', 'Beginner'),
    ('seed-long-walk', 'es', 'El largo viaje de la semilla', 'Una pequeña semilla viaja con el viento, descansa en la tierra y espera bajo la lluvia. En primavera, abre dos hojas verdes por primera vez.', 'Beginner'),
    ('seed-long-walk', 'fr', 'Le long voyage de la graine', 'Une petite graine voyage dans le vent, se pose dans la terre et attend sous la pluie. Au printemps, elle ouvre deux feuilles vertes.', 'Beginner'),
    ('moon-bell', 'en', 'Mira and the Moon Bell', 'Each night, a silver bell rings from the moon. Mira listens carefully and discovers it is the moon saying good night to every sleepy town.', 'Intermediate'),
    ('moon-bell', 'es', 'Mira y la campana de la luna', 'Cada noche suena una campana plateada desde la luna. Mira escucha con atención y descubre que la luna da las buenas noches a cada pueblo.', 'Intermediate'),
    ('moon-bell', 'fr', 'Mira et la cloche de la lune', 'Chaque nuit, une cloche argentée sonne depuis la lune. Mira découvre que la lune souhaite bonne nuit à tous les villages endormis.', 'Intermediate'),
    ('blue-kite', 'en', 'The Missing Blue Kite', 'When their blue kite disappears, Sami and Jo follow a trail of paper scraps. They find it resting in a tree and ask the whole neighborhood to help.', 'Beginner'),
    ('blue-kite', 'es', 'La cometa azul perdida', 'Cuando desaparece su cometa azul, Sami y Jo siguen un rastro de papelitos. La encuentran en un árbol y piden ayuda a todo el vecindario.', 'Beginner'),
    ('blue-kite', 'fr', 'Le cerf-volant bleu disparu', 'Quand leur cerf-volant bleu disparaît, Sami et Jo suivent des morceaux de papier. Ils le retrouvent dans un arbre et demandent de l’aide aux voisins.', 'Beginner'),
    ('river-library', 'en', 'Taro’s River Library', 'Taro places a little book box beside the river path. Readers leave a story and borrow another, so the box soon belongs to everyone.', 'Intermediate'),
    ('river-library', 'es', 'La biblioteca del río de Taro', 'Taro deja una pequeña caja de libros junto al río. Cada lector comparte un cuento y toma otro, y pronto la caja es de todos.', 'Intermediate'),
    ('river-library', 'fr', 'La bibliothèque de la rivière de Taro', 'Taro pose une petite boîte à livres près de la rivière. Chacun y dépose une histoire et en emprunte une autre; bientôt, elle appartient à tous.', 'Intermediate'),
    ('humming-garden', 'en', 'The Garden That Hummed', 'Lena waters the quiet garden each morning. One day, bees, leaves, and birds hum together, and she learns that a garden sounds happiest when it is cared for.', 'Intermediate'),
    ('humming-garden', 'es', 'El jardín que tarareaba', 'Lena riega el jardín tranquilo cada mañana. Un día, abejas, hojas y pájaros tararean juntos; Lena descubre que un jardín canta cuando alguien lo cuida.', 'Intermediate'),
    ('humming-garden', 'fr', 'Le jardin qui fredonnait', 'Lena arrose le jardin chaque matin. Un jour, les abeilles, les feuilles et les oiseaux fredonnent ensemble: un jardin chante quand on en prend soin.', 'Intermediate'),
    ('parcel-wind', 'en', 'A Parcel for the Wind', 'A paper parcel tumbles through town until Ivo catches it. Inside is a note asking for a seed to be planted, so he and his friends make a new garden.', 'Beginner'),
    ('parcel-wind', 'es', 'Un paquete para el viento', 'Un paquete de papel cruza el pueblo hasta que Ivo lo atrapa. Dentro hay una nota que pide plantar una semilla, y sus amigos crean un jardín nuevo.', 'Beginner'),
    ('parcel-wind', 'fr', 'Un colis pour le vent', 'Un paquet de papier traverse le village jusqu’à ce qu’Ivo l’attrape. Il contient une demande de planter une graine; avec ses amis, Ivo crée un nouveau jardin.', 'Beginner')
) AS story(slug, language_code, title, description, reading_level);

INSERT INTO book_page (edition_id, page_number, text_content)
SELECT id, 1, description
FROM book_edition
WHERE source_url LIKE '/content/original/%';
