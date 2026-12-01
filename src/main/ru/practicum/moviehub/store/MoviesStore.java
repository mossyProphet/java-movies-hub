package ru.practicum.moviehub.store;
import java.util.ArrayList;

public class MoviesStore {
    private final ArrayList<ru.practicum.moviehub.model.Movie> listOfMovies = new ArrayList<>();

    public ArrayList<ru.practicum.moviehub.model.Movie> getAll() {
        return new ArrayList<>(listOfMovies);
    }

    public void add(ru.practicum.moviehub.model.Movie movie) {
        listOfMovies.add(movie);
    }
}