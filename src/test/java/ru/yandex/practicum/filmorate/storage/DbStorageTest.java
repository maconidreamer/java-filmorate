package ru.yandex.practicum.filmorate.storage;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.EmbeddedDatabaseConnection;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import ru.yandex.practicum.filmorate.model.Film;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.model.User;
import ru.yandex.practicum.filmorate.storage.film.FilmDbStorage;
import ru.yandex.practicum.filmorate.storage.film.FilmStorage;
import ru.yandex.practicum.filmorate.storage.genre.GenreDbStorage;
import ru.yandex.practicum.filmorate.storage.mpa.MpaDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserDbStorage;
import ru.yandex.practicum.filmorate.storage.user.UserStorage;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@JdbcTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.ANY,
        connection = EmbeddedDatabaseConnection.H2
)
@Import({UserDbStorage.class, FilmDbStorage.class, GenreDbStorage.class, MpaDbStorage.class})
class DbStorageTest {
    private final UserStorage users;
    private final FilmStorage films;
    private final GenreDbStorage genres;
    private final MpaDbStorage mpa;

    @Autowired
    DbStorageTest(UserStorage users, FilmStorage films, GenreDbStorage genres, MpaDbStorage mpa) {
        this.users = users;
        this.films = films;
        this.genres = genres;
        this.mpa = mpa;
    }

    @Test
    void createsReadsUpdatesAndDeletesUser() {
        User user = createUser("anna");
        User another = createUser("ivan");

        assertThat(users.getAll()).extracting(User::getId)
                .containsExactly(user.getId(), another.getId());
        assertThat(users.getById(user.getId())).hasValueSatisfying(saved -> {
            assertThat(saved.getEmail()).isEqualTo("anna@example.com");
            assertThat(saved.getLogin()).isEqualTo("anna");
            assertThat(saved.getBirthday()).isEqualTo(LocalDate.of(2000, 1, 1));
        });

        user.setName("Анна");
        assertThat(users.update(user).getName()).isEqualTo("Анна");
        assertThat(users.getById(user.getId())).hasValueSatisfying(saved ->
                assertThat(saved.getName()).isEqualTo("Анна"));

        users.delete(user.getId());
        assertThat(users.getById(user.getId())).isEmpty();
    }

    @Test
    void addsAndRemovesFriendshipInOneDirection() {
        User anna = createUser("anna");
        User ivan = createUser("ivan");

        users.addFriendship(anna.getId(), ivan.getId());
        users.addFriendship(anna.getId(), ivan.getId());
        assertThat(users.getFriends(anna.getId())).extracting(User::getId)
                .containsExactly(ivan.getId());
        assertThat(users.getFriends(ivan.getId())).isEmpty();

        users.addFriendship(ivan.getId(), anna.getId());
        users.removeFriendship(anna.getId(), ivan.getId());

        assertThat(users.getFriends(anna.getId())).isEmpty();
        assertThat(users.getFriends(ivan.getId())).extracting(User::getId)
                .containsExactly(anna.getId());
    }

    @Test
    void createsReadsUpdatesAndDeletesFilm() {
        Film film = newFilm("Первый фильм");
        film.setMpa(new Mpa(1, null));
        film.setGenres(List.of(new Genre(2, null), new Genre(1, null), new Genre(2, null)));

        int id = films.create(film).getId();
        assertThat(films.getAll()).extracting(Film::getId).containsExactly(id);
        Film saved = films.getById(id).orElseThrow();
        assertThat(saved.getName()).isEqualTo("Первый фильм");
        assertThat(saved.getDescription()).isEqualTo("Описание");
        assertThat(saved.getReleaseDate()).isEqualTo(LocalDate.of(2001, 2, 3));
        assertThat(saved.getDuration()).isEqualTo(90);
        assertThat(saved.getMpa()).isEqualTo(new Mpa(1, "G"));
        assertThat(saved.getGenres())
                .containsExactly(new Genre(1, "Комедия"), new Genre(2, "Драма"));

        saved.setName("Новое название");
        saved.setMpa(new Mpa(2, null));
        saved.setGenres(List.of(new Genre(3, null)));
        assertThat(films.update(saved).getName()).isEqualTo("Новое название");

        Film updated = films.getById(id).orElseThrow();
        assertThat(updated.getName()).isEqualTo("Новое название");
        assertThat(updated.getMpa()).isEqualTo(new Mpa(2, "PG"));
        assertThat(updated.getGenres()).containsExactly(new Genre(3, "Мультфильм"));

        updated.setGenres(List.of());
        films.update(updated);
        assertThat(films.getById(id).orElseThrow().getGenres()).isEmpty();

        films.delete(id);
        assertThat(films.getById(id)).isEmpty();
    }

    @Test
    void countsUniqueLikesAndIncludesFilmsWithoutLikes() {
        int userId = createUser("anna").getId();
        int likedFilmId = films.create(newFilm("Первый фильм")).getId();
        int otherFilmId = films.create(newFilm("Второй фильм")).getId();

        films.addLike(likedFilmId, userId);
        films.addLike(likedFilmId, userId);
        assertThat(likeCountsByFilmId()).containsExactlyInAnyOrderEntriesOf(
                Map.of(likedFilmId, 1, otherFilmId, 0)
        );

        films.removeLike(likedFilmId, userId);
        assertThat(likeCountsByFilmId()).containsExactlyInAnyOrderEntriesOf(
                Map.of(likedFilmId, 0, otherFilmId, 0)
        );
    }

    @Test
    void readsGenresAndRatingsFromSqlScripts() {
        assertThat(genres.getGenres()).extracting(Genre::id)
                .containsExactly(1, 2, 3, 4, 5, 6);
        assertThat(genres.getGenreById(1)).contains(new Genre(1, "Комедия"));
        assertThat(genres.getGenreById(999)).isEmpty();

        assertThat(mpa.getRatings()).containsExactly(
                new Mpa(1, "G"), new Mpa(2, "PG"), new Mpa(3, "PG-13"),
                new Mpa(4, "R"), new Mpa(5, "NC-17")
        );
        assertThat(mpa.getRatingById(2)).contains(new Mpa(2, "PG"));
        assertThat(mpa.getRatingById(999)).isEmpty();
    }

    private User createUser(String login) {
        User user = new User();
        user.setLogin(login);
        user.setName(login);
        user.setEmail(login + "@example.com");
        user.setBirthday(LocalDate.of(2000, 1, 1));
        return users.create(user);
    }

    private Film newFilm(String name) {
        Film film = new Film();
        film.setName(name);
        film.setDescription("Описание");
        film.setReleaseDate(LocalDate.of(2001, 2, 3));
        film.setDuration(90);
        return film;
    }

    private Map<Integer, Integer> likeCountsByFilmId() {
        return films.getLikeCounts().entrySet().stream()
                .collect(Collectors.toMap(entry -> entry.getKey().getId(), Map.Entry::getValue));
    }
}