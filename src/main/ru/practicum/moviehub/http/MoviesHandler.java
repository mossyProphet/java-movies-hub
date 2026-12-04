package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MoviesHandler extends BaseHttpHandler {
    private static final String PREFIX = "/movies";
    private static final int MIN_YEAR = 1888;
    private static final int MAX_TITLE_LENGTH = 100;

    private final MoviesStore store;
    private final Gson gson = new Gson();

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        try {
            dispatch(ex);
        } catch (RuntimeException e) {
            try {
                sendError(ex, 500, "Internal server error");
            } catch (IOException | IllegalStateException ignored) {
                // ответ уже отправлен — игнорируем
            }
        }
    }

    private void dispatch(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String subPath = extractSubPath(path);

        if (subPath == null) {           // /moviesXYZ, /movies/1/2 и т.п.
            sendError(ex, 404, "Not found");
            return;
        }

        if (subPath.isEmpty()) {         // /movies
            handleCollection(ex);
        } else {                         // /movies/{id}
            handleItem(ex, subPath);
        }
    }

    /** "" для /movies; "{id}" для /movies/{id}; null для невалидного пути. */
    private String extractSubPath(String path) {
        if (!path.startsWith(PREFIX)) return null;
        String rest = path.substring(PREFIX.length());
        if (rest.isEmpty() || rest.equals("/")) return "";
        if (!rest.startsWith("/")) return null;
        String idPart = rest.substring(1);
        if (idPart.isEmpty() || idPart.contains("/")) return null;
        return idPart;
    }

    // ===================== collection =====================

    private void handleCollection(HttpExchange ex) throws IOException {
        switch (ex.getRequestMethod().toUpperCase()) {
            case "GET"  -> handleGetCollection(ex);
            case "POST" -> handlePost(ex);
            default     -> sendError(ex, 405, "Method not allowed");
        }
    }

    private void handleGetCollection(HttpExchange ex) throws IOException {
        String yearParam = extractQueryParam(ex.getRequestURI().getQuery(), "year");

        List<Movie> movies;
        if (yearParam == null) {
            movies = store.getAll();
        } else {
            Integer year = parseInteger(yearParam);
            if (year == null) {
                sendError(ex, 400, "Invalid year");
                return;
            }
            movies = store.getByYear(year);
        }
        sendJson(ex, 200, gson.toJson(movies));
    }

    private void handlePost(HttpExchange ex) throws IOException {
        String body = readBody(ex);

        Movie input;
        try {
            input = gson.fromJson(body, Movie.class);
        } catch (JsonSyntaxException e) {
            sendError(ex, 400, "Invalid JSON");
            return;
        }
        if (input == null) {
            sendError(ex, 400, "Invalid JSON");
            return;
        }

        List<String> errors = validate(input);
        if (!errors.isEmpty()) {
            sendError(ex, 422, "Validation failed", errors);
            return;
        }

        Movie created = store.add(new Movie(0, input.getTitle().trim(), input.getYear()));
        ex.getResponseHeaders().set("Location", PREFIX + "/" + created.getId());
        sendJson(ex, 201, gson.toJson(created));
    }

    // ======================= item =========================

    private void handleItem(HttpExchange ex, String idPart) throws IOException {
        switch (ex.getRequestMethod().toUpperCase()) {
            case "GET" -> {
                Integer id = parseId(idPart);
                if (id == null) {
                    sendError(ex, 400, "Invalid id"); return;
                }
                handleGetItem(ex, id);
            }
            case "DELETE" -> {
                Integer id = parseId(idPart);
                if (id == null) {
                    sendError(ex, 400, "Invalid id"); return;
                }
                handleDeleteItem(ex, id);
            }
            default -> sendError(ex, 405, "Method not allowed");
        }
    }

    private void handleGetItem(HttpExchange ex, int id) throws IOException {
        Optional<Movie> movie = store.getById(id);
        if (movie.isEmpty()) {
            sendError(ex, 404, "Movie not found");
            return;
        }
        sendJson(ex, 200, gson.toJson(movie.get()));
    }

    private void handleDeleteItem(HttpExchange ex, int id) throws IOException {
        if (store.deleteById(id)) {
            // 204 через общий sendJson (внутри он корректно не отправляет тело)
            sendJson(ex, 204, "");
        } else {
            sendError(ex, 404, "Movie not found");
        }
    }

    // ===================== helpers ========================

    private List<String> validate(Movie m) {
        List<String> errors = new ArrayList<>();

        String title = m.getTitle();
        if (title == null || title.isBlank()) {
            errors.add("title must not be blank");
        } else if (title.trim().length() > MAX_TITLE_LENGTH) {
            errors.add("title must be at most " + MAX_TITLE_LENGTH + " characters");
        }

        int currentYear = Year.now().getValue();
        if (m.getYear() < MIN_YEAR || m.getYear() > currentYear) {
            errors.add("year must be between " + MIN_YEAR + " and " + currentYear);
        }
        return errors;
    }

    private Integer parseId(String raw) {
        Integer id = parseInteger(raw);
        return (id == null || id <= 0) ? null : id;
    }

    private Integer parseInteger(String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String extractQueryParam(String query, String name) {
        if (query == null || query.isEmpty()) return null;
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq < 0) continue;
            if (pair.substring(0, eq).equals(name)) {
                return URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void sendError(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, gson.toJson(new ErrorResponse(message)));
    }

    private void sendError(HttpExchange ex, int status, String message, List<String> details)
            throws IOException {
        sendJson(ex, status, gson.toJson(new ErrorResponse(message, details)));
    }
}