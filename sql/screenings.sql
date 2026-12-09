-- Seminar 11: proiectiile filmelor (baza de date cinema)
-- Rulati intai cinema.sql (tabela movies), apoi acest script in Query Tool (F5).
-- Datele de test se adauga doar daca tabela screenings este goala.

CREATE TABLE IF NOT EXISTS screenings (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    movie_id   BIGINT        NOT NULL REFERENCES movies (id) ON DELETE CASCADE,
    date_time  TIMESTAMP     NOT NULL,
    hall       VARCHAR(20)   NOT NULL,
    price      NUMERIC(6, 2) NOT NULL CHECK (price > 0),
    capacity   INT           NOT NULL CHECK (capacity > 0),
    free_seats INT           NOT NULL,
    CHECK (free_seats BETWEEN 0 AND capacity)   -- nu se vand mai multe bilete decat locuri
);

-- filmul se cauta dupa titlu (id-urile pot diferi de la o baza de date la alta)
INSERT INTO screenings (movie_id, date_time, hall, price, capacity, free_seats)
SELECT m.id, v.date_time, v.hall, v.price, v.capacity, v.free_seats
FROM (VALUES
    -- octombrie 2026 (trecute)
    ('Inception',                     TIMESTAMP '2026-10-03 18:00', 'Sala 1', 30.00, 120,  12),
    ('Pulp Fiction',                  TIMESTAMP '2026-10-04 21:00', 'Sala 2', 25.00,  80,  30),
    ('Interstellar',                  TIMESTAMP '2026-10-10 20:30', 'Sala 1', 35.00, 120,   0),
    ('4 luni, 3 saptamani si 2 zile', TIMESTAMP '2026-10-15 19:00', 'Sala 3', 20.00,  50,  27),
    ('Parasite',                      TIMESTAMP '2026-10-24 19:00', 'Sala 2', 25.00,  80,  21),
    -- noiembrie 2026 (trecute)
    ('Oppenheimer',                   TIMESTAMP '2026-11-01 18:30', 'Sala 1', 40.00, 120,   5),
    ('Oppenheimer',                   TIMESTAMP '2026-11-08 18:30', 'Sala 1', 40.00, 120,   0),
    ('Moartea domnului Lazarescu',    TIMESTAMP '2026-11-14 17:00', 'Sala 3', 20.00,  50,  35),
    ('Django Unchained',              TIMESTAMP '2026-11-21 21:00', 'Sala 2', 30.00,  80,  10),
    ('Inception',                     TIMESTAMP '2026-11-28 20:00', 'Sala 1', 30.00, 120,  44),
    -- decembrie 2026 (unele trecute, altele viitoare)
    ('Interstellar',                  TIMESTAMP '2026-12-02 19:30', 'Sala 1', 35.00, 120,  60),
    ('Parasite',                      TIMESTAMP '2026-12-05 18:00', 'Sala 3', 25.00,  50,   3),
    ('Pulp Fiction',                  TIMESTAMP '2026-12-06 21:00', 'Sala 2', 25.00,  80,  80),
    ('Oppenheimer',                   TIMESTAMP '2026-12-12 18:30', 'Sala 1', 40.00, 120,  97),
    ('Django Unchained',              TIMESTAMP '2026-12-13 20:00', 'Sala 2', 30.00,  80,   1),
    ('Moartea domnului Lazarescu',    TIMESTAMP '2026-12-19 17:00', 'Sala 3', 20.00,  50,  50),
    ('Pulp Fiction',                  TIMESTAMP '2026-12-20 21:00', 'Sala 2', 30.00,  80,  75),
    ('4 luni, 3 saptamani si 2 zile', TIMESTAMP '2026-12-27 16:00', 'Sala 3', 20.00,  50,  12),
    -- ianuarie 2027 (viitoare)
    ('Inception',                     TIMESTAMP '2027-01-09 18:00', 'Sala 1', 35.00, 120, 120),
    ('Interstellar',                  TIMESTAMP '2027-01-10 20:00', 'Sala 1', 35.00, 120, 115),
    ('4 luni, 3 saptamani si 2 zile', TIMESTAMP '2027-01-16 19:00', 'Sala 3', 20.00,  50,  50),
    ('Oppenheimer',                   TIMESTAMP '2027-01-17 19:00', 'Sala 1', 40.00, 120,  90),
    ('Parasite',                      TIMESTAMP '2027-01-23 21:00', 'Sala 2', 25.00,  80,  78),
    ('Django Unchained',              TIMESTAMP '2027-01-24 18:00', 'Sala 2', 30.00,  80,  66)
) AS v(title, date_time, hall, price, capacity, free_seats)
JOIN movies m ON m.title = v.title
WHERE NOT EXISTS (SELECT 1 FROM screenings)
ORDER BY v.date_time;   -- id-urile generate urmeaza ordinea cronologica

-- verificare: biletele vandute si incasarile pe proiectie
SELECT s.id, m.title, m.director, s.date_time, s.hall, s.price, s.capacity, s.free_seats,
       s.capacity - s.free_seats             AS sold_tickets,
       (s.capacity - s.free_seats) * s.price AS income
FROM screenings s JOIN movies m ON m.id = s.movie_id
ORDER BY s.date_time;
