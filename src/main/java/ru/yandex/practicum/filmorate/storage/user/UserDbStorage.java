package ru.yandex.practicum.filmorate.storage.user;

import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.User;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Primary
@Repository
public class UserDbStorage implements UserStorage {
    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert insertUser;

    public UserDbStorage(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.insertUser = new SimpleJdbcInsert(jdbcTemplate)
                .withTableName("users")
                .usingColumns("email", "login", "name", "birthday")
                .usingGeneratedKeyColumns("ID");
    }

    @Override
    public List<User> getAll() {
        return jdbcTemplate.query(
                "SELECT id, email, login, name, birthday FROM users ORDER BY id",
                this::mapUser
        );
    }

    @Override
    public Optional<User> getById(Integer id) {
        return jdbcTemplate.query(
                "SELECT id, email, login, name, birthday FROM users WHERE id = ?",
                this::mapUser,
                id
        ).stream().findFirst();
    }

    @Override
    public User create(User user) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("email", user.getEmail())
                .addValue("login", user.getLogin())
                .addValue("name", user.getName())
                .addValue("birthday", user.getBirthday());

        user.setId(insertUser.executeAndReturnKey(parameters).intValue());
        return user;
    }

    @Override
    public User update(User user) {
        int updated = jdbcTemplate.update(
                "UPDATE users SET email = ?, login = ?, name = ?, birthday = ? WHERE id = ?",
                user.getEmail(), user.getLogin(), user.getName(), user.getBirthday(), user.getId()
        );
        if (updated == 0) {
            throw new NotFoundException("Пользователь с id=" + user.getId() + " не найден");
        }
        return user;
    }

    @Override
    public void delete(int id) {
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", id);
    }

    @Override
    public void addFriendship(int id, int friendId) {
        jdbcTemplate.update("""
                MERGE INTO friendships (user_id, friend_id) KEY (user_id, friend_id)
                VALUES (?, ?)
                """, id, friendId);
    }

    @Override
    public void removeFriendship(int id, int friendId) {
        jdbcTemplate.update(
                "DELETE FROM friendships WHERE user_id = ? AND friend_id = ?",
                id, friendId
        );
    }

    @Override
    public List<User> getFriends(int id) {
        return jdbcTemplate.query("""
                SELECT u.id, u.email, u.login, u.name, u.birthday
                FROM friendships f
                JOIN users u ON u.id = f.friend_id
                WHERE f.user_id = ?
                ORDER BY u.id
                """, this::mapUser, id);
    }

    @Override
    public List<User> getCommonFriends(int id, int otherId) {
        String sql = """
                SELECT first_user.id AS first_user_id,
                       other_user.id AS other_user_id,
                       u.id, u.email, u.login, u.name, u.birthday
                FROM (SELECT 1 AS anchor_id) anchor
                LEFT JOIN users first_user ON first_user.id = ?
                LEFT JOIN users other_user ON other_user.id = ?
                LEFT JOIN (
                    SELECT f1.friend_id
                    FROM friendships f1
                    JOIN friendships f2 ON f2.friend_id = f1.friend_id
                    WHERE f1.user_id = ? AND f2.user_id = ?
                ) common_friends ON 1 = 1
                LEFT JOIN users u ON u.id = common_friends.friend_id
                ORDER BY u.id
                """;

        return jdbcTemplate.query(sql, rows -> {
            // Запрос возвращает строку даже при пустом списке общих друзей.
            rows.next();

            if (rows.getObject("first_user_id") == null) {
                throw new NotFoundException("Пользователь с id=" + id + " не найден");
            }
            if (rows.getObject("other_user_id") == null) {
                throw new NotFoundException("Пользователь с id=" + otherId + " не найден");
            }

            List<User> commonFriends = new ArrayList<>();
            do {
                if (rows.getObject("id") != null) {
                    commonFriends.add(mapUser(rows, commonFriends.size()));
                }
            } while (rows.next());

            return commonFriends;
        }, id, otherId, id, otherId);
    }

    private User mapUser(ResultSet resultSet, int rowNumber) throws SQLException {
        User user = new User();
        user.setId(resultSet.getInt("id"));
        user.setEmail(resultSet.getString("email"));
        user.setLogin(resultSet.getString("login"));
        user.setName(resultSet.getString("name"));
        user.setBirthday(resultSet.getObject("birthday", LocalDate.class));
        return user;
    }
}