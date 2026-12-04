package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.model.Movie;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class MoviesApiTest {
    private static final String BASE = "http://localhost:8080";
    private static final String CT = "application/json; charset=UTF-8";
    private static final Gson gson = new Gson();

    private static MoviesServer server;
    private static HttpClient client;

    @BeforeAll
    static void beforeAll() {
        server = new MoviesServer();
        server.start();
        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @AfterAll
    static void afterAll() {
        if (server != null) server.stop();
    }

    @BeforeEach
    void reset() {
        server.getStore().clear();
    }

    // ==================== helpers ====================

    private HttpResponse<String> send(HttpRequest req) throws Exception {
        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpRequest.Builder req(String path) {
        return HttpRequest.newBuilder().uri(URI.create(BASE + path));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send(req(path).GET().build());
    }

    private HttpResponse<String> delete(String path) throws Exception {
        return send(req(path).DELETE().build());
    }

    private HttpResponse<String> post(String json) throws Exception {
        return send(req("/movies")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build());
    }

    private HttpResponse<String> postMovie(String title, int year) throws Exception {
        return post(gson.toJson(Map.of("title", title, "year", year)));
    }

    private Movie createMovie(String title, int year) throws Exception {
        HttpResponse<String> resp = postMovie(title, year);
        assertEquals(201, resp.statusCode(), "setup: POST должен вернуть 201");
        return gson.fromJson(resp.body(), Movie.class);
    }

    private List<Movie> listFrom(HttpResponse<String> resp) {
        return gson.fromJson(resp.body(), new ListOfMoviesTypeToken());
    }

    // ============== GET /movies (коллекция) ==============

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpResponse<String> resp = get("/movies");
        assertEquals(200, resp.statusCode());
        assertEquals(CT, resp.headers().firstValue("Content-Type").orElse(""));
        assertEquals("[]", resp.body().trim());
    }

    @Test
    void getMovies_whenNotEmpty_returnsAllMovies() throws Exception {
        createMovie("A", 2000);
        createMovie("B", 2001);

        HttpResponse<String> resp = get("/movies");
        assertEquals(200, resp.statusCode());
        assertEquals(CT, resp.headers().firstValue("Content-Type").orElse(""));

        List<Movie> movies = listFrom(resp);
        assertEquals(2, movies.size());
        assertEquals("A", movies.get(0).getTitle());
        assertEquals("B", movies.get(1).getTitle());
    }

    // ============== POST /movies ==============

    @Test
    void postMovie_valid_returns201WithLocationAndBody() throws Exception {
        HttpResponse<String> resp = postMovie("Inception", 2010);

        assertEquals(201, resp.statusCode());
        assertEquals(CT, resp.headers().firstValue("Content-Type").orElse(""));

        Movie created = gson.fromJson(resp.body(), Movie.class);
        assertNotNull(created);
        assertTrue(created.getId() > 0);
        assertEquals("Inception", created.getTitle());
        assertEquals(2010, created.getYear());

        assertEquals("/movies/" + created.getId(),
                resp.headers().firstValue("Location").orElse(""));
    }

    @Test
    void postMovie_ignoresClientSuppliedId_andAssignsOwn() throws Exception {
        HttpResponse<String> resp = post("{\"id\":999,\"title\":\"X\",\"year\":2000}");
        assertEquals(201, resp.statusCode());
        Movie created = gson.fromJson(resp.body(), Movie.class);
        assertNotEquals(999, created.getId());
    }

    @Test
    void postMovie_invalidJson_returns400() throws Exception {
        HttpResponse<String> resp = post("{ not valid json ");
        assertEquals(400, resp.statusCode());
        assertTrue(resp.body().contains("\"error\""));
    }

    @Test
    void postMovie_emptyBody_returns400() throws Exception {
        HttpResponse<String> resp = post("");
        assertEquals(400, resp.statusCode());
    }

    @Test
    void postMovie_blankTitle_returns422() throws Exception {
        HttpResponse<String> resp = postMovie("   ", 2010);
        assertEquals(422, resp.statusCode());
        assertTrue(resp.body().contains("Validation failed"));
    }

    @Test
    void postMovie_missingTitle_returns422() throws Exception {
        HttpResponse<String> resp = post("{\"year\":2010}");
        assertEquals(422, resp.statusCode());
    }

    @Test
    void postMovie_yearTooOld_returns422() throws Exception {
        HttpResponse<String> resp = postMovie("Old", 1800);
        assertEquals(422, resp.statusCode());
    }

    @Test
    void postMovie_yearInFuture_returns422() throws Exception {
        HttpResponse<String> resp = postMovie("Future", 9999);
        assertEquals(422, resp.statusCode());
    }

    // ============== GET /movies/{id} ==============

    @Test
    void getMovie_existing_returns200WithMovie() throws Exception {
        Movie m = createMovie("Inception", 2010);

        HttpResponse<String> resp = get("/movies/" + m.getId());
        assertEquals(200, resp.statusCode());
        assertEquals(CT, resp.headers().firstValue("Content-Type").orElse(""));

        Movie found = gson.fromJson(resp.body(), Movie.class);
        assertEquals(m.getId(), found.getId());
        assertEquals("Inception", found.getTitle());
        assertEquals(2010, found.getYear());
    }

    @Test
    void getMovie_notFound_returns404() throws Exception {
        HttpResponse<String> resp = get("/movies/999");
        assertEquals(404, resp.statusCode());
        assertTrue(resp.body().toLowerCase().contains("not found"));
    }

    @Test
    void getMovie_nonNumericId_returns400() throws Exception {
        HttpResponse<String> resp = get("/movies/abc");
        assertEquals(400, resp.statusCode());
    }

    @Test
    void getMovie_negativeId_returns400() throws Exception {
        HttpResponse<String> resp = get("/movies/-1");
        assertEquals(400, resp.statusCode());
    }

    @Test
    void getMovie_zeroId_returns400() throws Exception {
        HttpResponse<String> resp = get("/movies/0");
        assertEquals(400, resp.statusCode());
    }

    // ============== DELETE /movies/{id} ==============

    @Test
    void deleteMovie_existing_returns204EmptyBody_andRemoves() throws Exception {
        Movie m = createMovie("A", 2000);

        HttpResponse<String> resp = delete("/movies/" + m.getId());
        assertEquals(204, resp.statusCode());
        assertEquals("", resp.body(), "204 не должен иметь тела");

        // Повторный GET уже 404
        assertEquals(404, get("/movies/" + m.getId()).statusCode());
        // Список пуст
        assertEquals("[]", get("/movies").body().trim());
    }

    @Test
    void deleteMovie_notFound_returns404() throws Exception {
        HttpResponse<String> resp = delete("/movies/999");
        assertEquals(404, resp.statusCode());
    }

    @Test
    void deleteMovie_invalidId_returns400() throws Exception {
        HttpResponse<String> resp = delete("/movies/abc");
        assertEquals(400, resp.statusCode());
    }

    // ============== GET /movies?year= ==============

    @Test
    void getMovies_filterByYear_returnsMatchingOnly() throws Exception {
        createMovie("A", 2000);
        createMovie("B", 2000);
        createMovie("C", 2001);

        HttpResponse<String> resp = get("/movies?year=2000");
        assertEquals(200, resp.statusCode());

        List<Movie> movies = listFrom(resp);
        assertEquals(2, movies.size());
        assertTrue(movies.stream().allMatch(mv -> mv.getYear() == 2000));
    }

    @Test
    void getMovies_filterByYear_noMatches_returnsEmptyArray() throws Exception {
        createMovie("A", 2000);

        HttpResponse<String> resp = get("/movies?year=1999");
        assertEquals(200, resp.statusCode());
        assertEquals("[]", resp.body().trim());
    }

    @Test
    void getMovies_filterByYear_invalid_returns400() throws Exception {
        HttpResponse<String> resp = get("/movies?year=abc");
        assertEquals(400, resp.statusCode());
    }

    @Test
    void getMovies_filterByYear_empty_returns400() throws Exception {
        HttpResponse<String> resp = get("/movies?year=");
        assertEquals(400, resp.statusCode());
    }

    // ============== 405 Method Not Allowed ==============

    @Test
    void putMovies_returns405() throws Exception {
        HttpResponse<String> resp = send(req("/movies")
                .PUT(HttpRequest.BodyPublishers.ofString("{}"))
                .build());
        assertEquals(405, resp.statusCode());
    }

    @Test
    void putMovieById_returns405() throws Exception {
        Movie m = createMovie("A", 2000);
        HttpResponse<String> resp = send(req("/movies/" + m.getId())
                .PUT(HttpRequest.BodyPublishers.ofString("{}"))
                .build());
        assertEquals(405, resp.statusCode());
    }

    @Test
    void patchMovies_returns405() throws Exception {
        HttpResponse<String> resp = send(req("/movies")
                .method("PATCH", HttpRequest.BodyPublishers.noBody())
                .build());
        assertEquals(405, resp.statusCode());
    }

    // ============== Роутинг по пути ==============

    @Test
    void getMovies_withExtraSegment_returns404() throws Exception {
        HttpResponse<String> resp = get("/movies/1/2");
        assertEquals(404, resp.statusCode());
    }

    @Test
    void getMovies_wrongPrefix_returns404() throws Exception {
        HttpResponse<String> resp = get("/moviesXYZ");
        assertEquals(404, resp.statusCode());
    }
}