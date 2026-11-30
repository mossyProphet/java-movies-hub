package ru.practicum.moviehub.http;

import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.util.List;

public class MoviesHandler extends BaseHttpHandler {
    private final MoviesStore store;

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();

        if (method.equalsIgnoreCase("GET")) {
            String json = toJson(store.getAll());
            sendJson(ex, 200, json);
            return;
        }

        sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
    }

    private String toJson(List<Movie> movies) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < movies.size(); i++) {
            Movie m = movies.get(i);
            if (i > 0) {
                sb.append(",");
            }
            sb.append("{\"id\":").append(m.getId())
                    .append(",\"title\":\"").append(escapeJson(m.getTitle()))
                    .append("\",\"year\":").append(m.getYear())
                    .append("}");
        }
        return sb.append("]").toString();
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}