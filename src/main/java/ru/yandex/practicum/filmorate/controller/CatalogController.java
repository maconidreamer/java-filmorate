package ru.yandex.practicum.filmorate.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import ru.yandex.practicum.filmorate.model.Genre;
import ru.yandex.practicum.filmorate.model.Mpa;
import ru.yandex.practicum.filmorate.service.GenreService;
import ru.yandex.practicum.filmorate.service.MpaService;

import java.util.List;

@RestController
public class CatalogController {
    private final GenreService genreService;
    private final MpaService mpaService;

    public CatalogController(GenreService genreService, MpaService mpaService) {
        this.genreService = genreService;
        this.mpaService = mpaService;
    }

    @GetMapping("/genres")
    public List<Genre> getGenres() {
        return genreService.getGenres();
    }

    @GetMapping("/genres/{id}")
    public Genre getGenreById(@PathVariable("id") int id) {
        return genreService.getGenreById(id);
    }

    @GetMapping("/mpa")
    public List<Mpa> getRatings() {
        return mpaService.getRatings();
    }

    @GetMapping("/mpa/{id}")
    public Mpa getRatingById(@PathVariable("id") int id) {
        return mpaService.getRatingById(id);
    }
}