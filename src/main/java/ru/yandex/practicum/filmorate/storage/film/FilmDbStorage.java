package ru.yandex.practicum.filmorate.storage.film;

import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Primary
@Repository
public class FilmDbStorage implements FilmStorage {
    private static final String FILM_SELECT = """
            SELECT f.id, f.name, f.description, f.release_date, f.duration,
                   m.id AS mpa_id, m.name AS mpa_name,
                   g.id AS genre_id, g.name AS genre_name
            FROM films f
            LEFT JOIN mpa m ON m.id = f.mpa_id
            LEFT JOIN film_genres fg ON fg.film_id = f.id
            LEFT JOIN genres g ON g.id = fg.genre_id
            """;
    private static final String FILM_ORDER = "ORDER BY f.id, g.id";

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert insertFilm;

    public FilmDbStorage(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.insertFilm = new SimpleJdbcInsert(jdbcTemplate)
                .withTableName("films")
                .usingColumns("name", "description", "release_date", "duration", "mpa_id")
                .usingGeneratedKeyColumns("ID");
    }

    @Override
    public List<Film> getAll() {
        return jdbcTemplate.query(FILM_SELECT + FILM_ORDER, this::mapFilms);
    }

    @Override
    public Optional<Film> getById(Integer id) {
        List<Film> films = jdbcTemplate.query(
                FILM_SELECT + "WHERE f.id = ? " + FILM_ORDER,
                this::mapFilms,
                id
        );
        return films.stream().findFirst();
    }

    @Override
    @Transactional
    public Film create(Film film) {
        Integer mpaId = findMpaId(film.getMpa());
        Set<Integer> genreIds = findGenreIds(film.getGenres());

        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("name", film.getName())
                .addValue("description", film.getDescription())
                .addValue("release_date", film.getReleaseDate())
                .addValue("duration", film.getDuration())
                .addValue("mpa_id", mpaId);

        int id = insertFilm.executeAndReturnKey(parameters).intValue();
        insertGenres(id, genreIds);
        return requireFilm(id);
    }

    @Override
    @Transactional
    public Film update(Film film) {
        Integer mpaId = findMpaId(film.getMpa());
        Set<Integer> genreIds = findGenreIds(film.getGenres());
        int updated = jdbcTemplate.update("""
                UPDATE films SET name = ?, description = ?, release_date = ?, duration = ?, mpa_id = ?
                WHERE id = ?
                """, film.getName(), film.getDescription(), film.getReleaseDate(),
                film.getDuration(), mpaId, film.getId());

        if (updated == 0) {
            throw new NotFoundException("Фильм с id=" + film.getId() + " не найден");
        }
        jdbcTemplate.update("DELETE FROM film_genres WHERE film_id = ?", film.getId());
        insertGenres(film.getId(), genreIds);
        return requireFilm(film.getId());
    }

    @Override
    public void delete(int id) {
        jdbcTemplate.update("DELETE FROM films WHERE id = ?", id);
    }

    @Override
    public void addLike(int id, int userId) {
        jdbcTemplate.update("""
                MERGE INTO film_likes (film_id, user_id) KEY (film_id, user_id)
                VALUES (?, ?)
                """, id, userId);
    }

    @Override
    public void removeLike(int id, int userId) {
        jdbcTemplate.update(
                "DELETE FROM film_likes WHERE film_id = ? AND user_id = ?",
                id, userId
        );
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<Film, Integer> getLikeCounts() {
        Map<Integer, Integer> counts = jdbcTemplate.query("""
                SELECT film_id, COUNT(*) AS like_count
                FROM film_likes
                GROUP BY film_id
                """, resultSet -> {
            Map<Integer, Integer> countsByFilmId = new HashMap<>();
            while (resultSet.next()) {
                countsByFilmId.put(resultSet.getInt("film_id"), resultSet.getInt("like_count"));
            }
            return countsByFilmId;
        });

        Map<Film, Integer> result = new LinkedHashMap<>();
        for (Film film : getAll()) {
            result.put(film, counts.getOrDefault(film.getId(), 0));
        }
        return result;
    }

    @Override
    public List<Film> getPopular(int count) {
        String sql = FILM_SELECT + """
                JOIN (
                    SELECT ranked.id AS film_id, COUNT(l.user_id) AS like_count
                    FROM films ranked
                    LEFT JOIN film_likes l ON l.film_id = ranked.id
                    GROUP BY ranked.id
                    ORDER BY like_count DESC, ranked.id
                    LIMIT ?
                ) popular ON popular.film_id = f.id
                ORDER BY popular.like_count DESC, f.id, g.id
                """;

        return jdbcTemplate.query(sql, this::mapFilms, count);
    }

    private List<Film> mapFilms(ResultSet resultSet) throws SQLException {
        Map<Integer, Film> films = new LinkedHashMap<>();
        while (resultSet.next()) {
            int id = resultSet.getInt("id");
            Film film = films.get(id);
            if (film == null) {
                film = mapFilm(resultSet, id);
                films.put(id, film);
            }
            Integer genreId = resultSet.getObject("genre_id", Integer.class);
            if (genreId != null) {
                film.getGenres().add(new Genre(genreId, resultSet.getString("genre_name")));
            }
        }
        return List.copyOf(films.values());
    }

    private Film mapFilm(ResultSet resultSet, int id) throws SQLException {
        Film film = new Film();
        film.setId(id);
        film.setName(resultSet.getString("name"));
        film.setDescription(resultSet.getString("description"));
        film.setReleaseDate(resultSet.getObject("release_date", LocalDate.class));
        film.setDuration(resultSet.getInt("duration"));

        Integer mpaId = resultSet.getObject("mpa_id", Integer.class);
        if (mpaId != null) {
            film.setMpa(new Mpa(mpaId, resultSet.getString("mpa_name")));
        }
        return film;
    }

    private Film requireFilm(int id) {
        return getById(id)
                .orElseThrow(() -> new NotFoundException("Фильм с id=" + id + " не найден"));
    }

    private Integer findMpaId(Mpa mpa) {
        if (mpa == null) {
            return null;
        }
        Integer id = mpa.id();
        if (id == null || id <= 0) {
            throw new ValidationException("У рейтинга MPA должен быть положительный id");
        }
        if (jdbcTemplate.queryForList("SELECT id FROM mpa WHERE id = ?", Integer.class, id).isEmpty()) {
            throw new NotFoundException("Рейтинг MPA с id=" + id + " не найден");
        }
        return id;
    }

    private Set<Integer> findGenreIds(List<Genre> genres) {
        if (genres == null || genres.isEmpty()) {
            return Set.of();
        }

        Set<Integer> availableIds = new HashSet<>(
                jdbcTemplate.queryForList("SELECT id FROM genres", Integer.class)
        );
        Set<Integer> ids = new LinkedHashSet<>();
        for (Genre genre : genres) {
            if (genre == null || genre.id() == null || genre.id() <= 0) {
                throw new ValidationException("У жанра должен быть положительный id");
            }
            if (!availableIds.contains(genre.id())) {
                throw new NotFoundException("Жанр с id=" + genre.id() + " не найден");
            }
            ids.add(genre.id());
        }
        return ids;
    }

    private void insertGenres(int filmId, Set<Integer> genreIds) {
        List<Object[]> rows = genreIds.stream()
                .map(genreId -> new Object[]{filmId, genreId})
                .toList();
        if (!rows.isEmpty()) {
            jdbcTemplate.batchUpdate("INSERT INTO film_genres (film_id, genre_id) VALUES (?, ?)", rows);
        }
    }
}