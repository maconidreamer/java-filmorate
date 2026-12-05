package ru.yandex.practicum.filmorate.storage;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;

import java.util.List;
import java.util.Optional;

@Repository
public class CatalogDbStorage {
    private static final RowMapper<Genre> GENRE_MAPPER =
            (rs, rowNum) -> new Genre(rs.getInt("id"), rs.getString("name"));

    private static final RowMapper<Mpa> MPA_MAPPER =
            (rs, rowNum) -> new Mpa(rs.getInt("id"), rs.getString("name"));

    private final JdbcTemplate jdbcTemplate;

    public CatalogDbStorage(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Genre> getGenres() {
        return jdbcTemplate.query("SELECT id, name FROM genres ORDER BY id", GENRE_MAPPER);
    }

    public Optional<Genre> getGenreById(int id) {
        return jdbcTemplate.query("SELECT id, name FROM genres WHERE id = ?", GENRE_MAPPER, id)
                .stream().findFirst();
    }

    public List<Mpa> getRatings() {
        return jdbcTemplate.query("SELECT id, name FROM mpa ORDER BY id", MPA_MAPPER);
    }

    public Optional<Mpa> getRatingById(int id) {
        return jdbcTemplate.query("SELECT id, name FROM mpa WHERE id = ?", MPA_MAPPER, id)
                .stream().findFirst();
    }
}