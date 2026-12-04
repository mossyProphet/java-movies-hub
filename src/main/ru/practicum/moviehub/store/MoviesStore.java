package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class MoviesStore {
    private final List<Movie> listOfMovies = new ArrayList<>();
    private int nextId = 1;

    public List<Movie> getAll() {
        return new ArrayList<>(listOfMovies);
    }

    /**
     * Добавляет новый фильм и присваивает ему id.
     * id выдаётся хранилищем и не переиспользуется после удаления.
     */
    public Movie add(Movie movie) {
        movie.setId(nextId++);
        listOfMovies.add(movie);
        return movie;
    }

    /**
     * Получение фильма по id.
     */
    public Optional<Movie> getById(int id) {
        return listOfMovies.stream()
                .filter(movie -> movie.getId() == id)
                .findFirst();
    }

    /**
     * Удаление фильма по id.
     *
     * @return true, если фильм был найден и удалён
     */
    public boolean deleteById(int id) {
        return listOfMovies.removeIf(movie -> movie.getId() == id);
    }

    /**
     * Фильтрация фильмов по году выпуска.
     */
    public List<Movie> getByYear(int year) {
        return listOfMovies.stream()
                .filter(movie -> movie.getYear() == year)
                .collect(Collectors.toList());
    }

    public void clear() {
        listOfMovies.clear();
        nextId = 1;
    }
}