package ru.yandex.practicum.filmorate.storage.mpa;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.model.Mpa;

import java.util.List;
import java.util.Optional;

@Repository
public class MpaDbStorage {
    private static final RowMapper<Mpa> MPA_MAPPER =
            (rs, rowNum) -> new Mpa(rs.getInt("id"), rs.getString("name"));

    private final JdbcTemplate jdbcTemplate;

    public MpaDbStorage(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Mpa> getRatings() {
        return jdbcTemplate.query(
                "SELECT id, name FROM mpa ORDER BY id",
                MPA_MAPPER
        );
    }

    public Optional<Mpa> getRatingById(int id) {
        return jdbcTemplate.query(
                "SELECT id, name FROM mpa WHERE id = ?",
                MPA_MAPPER,
                id
        ).stream().findFirst();
    }
}