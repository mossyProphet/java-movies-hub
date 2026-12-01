package ru.practicum.moviehub.store;
import ru.practicum.moviehub.model.Movie;
import java.util.ArrayList;

public class MoviesStore {
    private final ArrayList<Movie> listOfMovies = new ArrayList<>();

    public ArrayList<Movie> getAll() {
        return new ArrayList<>(listOfMovies);
    }

    public void add(Movie movie) {
        listOfMovies.add(movie);
    }
}