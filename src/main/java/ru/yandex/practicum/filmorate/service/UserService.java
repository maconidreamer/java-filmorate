package ru.yandex.practicum.filmorate.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.exception.ValidationException;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
public class UserService {
    private final UserStorage userStorage;

    @Autowired
    public UserService(UserStorage userStorage) {
        this.userStorage = userStorage;
    }

    public List<User> getAll() {
        return userStorage.getAll();
    }

    public User getById(Integer id) {
        return userStorage.getById(id)
                .orElseThrow(() -> new NotFoundException(
                        "Пользователь с id=" + id + " не найден"
                ));
    }

    public User create(User user) {
        validateUser(user);
        User created = userStorage.create(user);
        log.info("Добавлен пользователь: id={}, login={}",
                created.getId(), created.getLogin());
        return created;
    }

    public User update(User user) {
        getById(user.getId());
        validateUser(user);
        User updated = userStorage.update(user);
        log.info("Обновлён пользователь: id={}, login={}",
                updated.getId(), updated.getLogin());
        return updated;
    }

    public void addFriend(int id, int friendId) {
        validateUsers(id, friendId);
        userStorage.addFriendship(id, friendId);
        log.debug("Добавлена дружба: userId={}, friendId={}", id, friendId);
    }

    public void removeFriend(int id, int friendId) {
        validateUsers(id, friendId);
        userStorage.removeFriendship(id, friendId);
        log.debug("Удалена дружба: userId={}, friendId={}", id, friendId);
    }

    public List<User> getFriends(int id) {
        getById(id);
        return userStorage.getFriends(id);
    }

    public List<User> getCommonFriends(int id, int otherId) {
        if (id == otherId) {
            getById(id);
            throw new ValidationException(
                    "Идентификаторы пользователей должны различаться"
            );
        }

        return userStorage.getCommonFriends(id, otherId);
    }

    private void validateUsers(int id, int otherId) {
        getById(id);
        getById(otherId);

        if (id == otherId) {
            throw new ValidationException(
                    "Идентификаторы пользователей должны различаться"
            );
        }
    }

    private void validateUser(User user) {
        if (user.getEmail() == null
                || user.getEmail().isBlank()
                || !user.getEmail().contains("@")) {

            log.warn("Ошибка валидации пользователя: некорректный email");

            throw new ValidationException(
                    "Электронная почта не может быть пустой и должна содержать символ @"
            );
        }

        if (user.getLogin() == null
                || user.getLogin().isBlank()
                || user.getLogin().contains(" ")) {

            log.warn("Ошибка валидации пользователя: некорректный login");

            throw new ValidationException(
                    "Логин не может быть пустым и содержать пробелы"
            );
        }

        if (user.getName() == null || user.getName().isBlank()) {
            user.setName(user.getLogin());
        }

        if (user.getBirthday() != null
                && user.getBirthday().isAfter(LocalDate.now())) {

            log.warn("Ошибка валидации пользователя: дата рождения в будущем");

            throw new ValidationException(
                    "Дата рождения не может быть в будущем"
            );
        }
    }
}