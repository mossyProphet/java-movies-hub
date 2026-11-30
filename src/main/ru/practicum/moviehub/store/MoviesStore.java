package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.ArrayList;
import java.util.List;

public class MoviesStore {
    private final List<Movie> listOfMovies = new ArrayList<>();

    public List<Movie> getAll() {
        return new ArrayList<>(listOfMovies);
    }

    public void add(Movie movie) {
        listOfMovies.add(movie);
    }
}