package ru.yandex.practicum.filmorate.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import ru.yandex.practicum.filmorate.exception.NotFoundException;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.storage.CatalogDbStorage;

import java.util.List;

@RestController
public class CatalogController {
    private final CatalogDbStorage catalogStorage;

    public CatalogController(CatalogDbStorage catalogStorage) {
        this.catalogStorage = catalogStorage;
    }

    @GetMapping("/genres")
    public List<Genre> getGenres() {
        return catalogStorage.getGenres();
    }

    @GetMapping("/genres/{id}")
    public Genre getGenreById(@PathVariable("id") int id) {
        return catalogStorage.getGenreById(id)
                .orElseThrow(() -> new NotFoundException("Жанр с id=" + id + " не найден"));
    }

    @GetMapping("/mpa")
    public List<Mpa> getRatings() {
        return catalogStorage.getRatings();
    }

    @GetMapping("/mpa/{id}")
    public Mpa getRatingById(@PathVariable("id") int id) {
        return catalogStorage.getRatingById(id)
                .orElseThrow(() -> new NotFoundException("Рейтинг MPA с id=" + id + " не найден"));
    }
}