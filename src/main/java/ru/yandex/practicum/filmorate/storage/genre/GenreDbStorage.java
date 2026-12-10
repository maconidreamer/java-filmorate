package ru.yandex.practicum.filmorate.storage.genre;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.model.Genre;

import java.util.List;
import java.util.Optional;

@Repository
public class GenreDbStorage {
    private static final RowMapper<Genre> GENRE_MAPPER =
            (rs, rowNum) -> new Genre(rs.getInt("id"), rs.getString("name"));

    private final JdbcTemplate jdbcTemplate;

    public GenreDbStorage(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Genre> getGenres() {
        return jdbcTemplate.query(
                "SELECT id, name FROM genres ORDER BY id",
                GENRE_MAPPER
        );
    }

    public Optional<Genre> getGenreById(int id) {
        return jdbcTemplate.query(
                "SELECT id, name FROM genres WHERE id = ?",
                GENRE_MAPPER,
                id
        ).stream().findFirst();
    }
}