package com.nourish.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.nourish.TestcontainersConfiguration;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * THE ACCEPTANCE TEST. Replays all 47 requests recorded from the Python server, in the original
 * order, against this app, and checks every answer against its recording.
 *
 * It follows contract/capture.sh line by line. Order matters: later recordings depend on writes
 * made by earlier ones (the meal confirmed in 34 is confirmed in 35, and so on), so this starts
 * from a fresh database and nothing else may change it. That is why it is not an ApiTest.
 *
 * It talks to a real server on a real port with a real HTTP client, so the real Tomcat multipart
 * parser, JSON settings and CORS filter are in play, as they will be for the phone app.
 *
 * "Same" means what contract/README.md says: same status, same JSON (key order and 2000 vs 2000.0
 * ignored), same text for hand-written errors, status only for framework validation errors.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"nourish.today=2026-12-11", "nourish.mode=mock", "nourish.dev-endpoints=true"})
@Import(TestcontainersConfiguration.class)
class FullReplayTest {

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    private int number = 0;                       // which recording the next request is compared with
    private final List<String> problems = new ArrayList<>();
    private String lastBody = "";

    /** Sends a request, then compares the answer with the next recording. */
    private void expectNext(HttpRequest.Builder request) throws Exception {
        number++;
        HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        lastBody = response.body();
        var expected = Contract.load(number);
        for (String difference : Contract.differences(expected, response.statusCode(), response.body())) {
            problems.add(expected.file() + "  " + difference);
        }
    }

    private HttpRequest.Builder get(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private HttpRequest.Builder post(String path) {
        return get(path).POST(HttpRequest.BodyPublishers.noBody());
    }

    private HttpRequest.Builder postJson(String path, String body) {
        return get(path).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
    }

    private HttpRequest.Builder putJson(String path, String body) {
        return get(path).header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(body));
    }

    // ---- multipart, built by hand like curl -F does ----

    private record Part(String name, String filename, byte[] content) {}

    private HttpRequest.Builder upload(String path, Part... parts) throws Exception {
        String boundary = "----nourish" + System.nanoTime();
        var body = new ByteArrayOutputStream();
        for (Part part : parts) {
            body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + part.name() + "\"; filename=\""
                    + part.filename() + "\"\r\nContent-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            body.write(part.content());
            body.write("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        body.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return get(path).header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
    }

    private static byte[] jpeg(Color colour) throws Exception {
        var image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(colour);
        g.fillRect(0, 0, 64, 64);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }

    @Test
    void everyRecordedAnswerMatches() throws Exception {
        byte[] before = jpeg(Color.WHITE);
        byte[] after = jpeg(Color.GRAY);
        byte[] notAnImage = "not an image\n".getBytes(StandardCharsets.UTF_8);

        // ---------- reads ----------
        expectNext(get("/api/health"));                                           // 01
        expectNext(get("/api/residents"));                                        // 02
        for (int r = 1; r <= 3; r++) {
            expectNext(get("/api/residents/" + r + "/meals"));                    // 03 to 05
        }
        expectNext(get("/api/meals/unlogged?meal_type=breakfast"));               // 06
        expectNext(get("/api/meals/unlogged?meal_type=lunch"));                   // 07
        expectNext(get("/api/meals/1"));                                          // 08
        expectNext(get("/api/menu-items"));                                       // 09
        for (int r = 1; r <= 3; r++) {
            expectNext(get("/api/menu-items?resident_id=" + r));                  // 10 to 12
        }
        expectNext(get("/api/supplements"));                                      // 13
        expectNext(get("/api/residents/1/supplements"));                          // 14
        expectNext(get("/api/residents/1/weight"));                               // 15
        for (int r = 1; r <= 3; r++) {
            expectNext(get("/api/residents/" + r + "/intake-history"));           // 16 to 18
        }
        expectNext(get("/api/residents/1/intake-history?days=7"));                // 19
        expectNext(get("/api/residents/1/intake-history?days=0"));                // 20
        expectNext(get("/api/residents/1/intake-history?days=500"));              // 21
        expectNext(get("/api/residents/1/health-assessment"));                    // 22

        // ---------- error cases ----------
        expectNext(get("/api/residents/999999/meals"));                           // 23
        expectNext(get("/api/meals/999999"));                                     // 24
        expectNext(postJson("/api/residents/1/weight", "{\"weight_kg\": 10}"));   // 25
        expectNext(postJson("/api/residents/999999/weight", "{\"weight_kg\": 70}")); // 26
        expectNext(postJson("/api/meals/1/confirm", "{\"items\":[{\"menu_item_id\":1,\"percent_eaten\":50}]}")); // 27
        expectNext(postJson("/api/meals/1/confirm", "{\"items\":[{\"menu_item_id\":1,\"percent_eaten\":101}]}")); // 28
        expectNext(post("/api/meals/1/analyze"));                                 // 29

        // ---------- the write flow on meal 1 (resident 1, breakfast) ----------
        expectNext(upload("/api/meals/1/check-before", new Part("before", "before.jpg", before)));              // 30
        expectNext(upload("/api/meals/1/check-before", new Part("before", "bad.jpg", notAnImage)));             // 31
        expectNext(upload("/api/meals/1/analyze", new Part("before", "before.jpg", before), new Part("after", "after.jpg", after))); // 32
        int analysisId = json.readTree(lastBody).get("analysis_id").asInt();
        expectNext(upload("/api/meals/1/analyze", new Part("before", "bad.jpg", notAnImage), new Part("after", "after.jpg", after))); // 33

        // Percents 100, 50, 25, 0 and 75 are given to the foods in the order the meal lists them.
        // Meal 1 has 4 foods, so the 75 is not used (capture.sh zips the two lists).
        JsonNode foods = json.readTree(fetch("/api/meals/1")).get("items");
        int[] percents = {100, 50, 25, 0, 75};
        var items = new StringBuilder();
        for (int i = 0; i < foods.size() && i < percents.length; i++) {
            items.append(i == 0 ? "" : ",")
                    .append("{\"menu_item_id\":").append(foods.get(i).get("id").asInt())
                    .append(",\"percent_eaten\":").append(percents[i]).append("}");
        }
        expectNext(postJson("/api/meals/1/confirm", "{\"analysis_id\":" + analysisId + ",\"items\":[" + items + "]}")); // 34
        expectNext(get("/api/meals/1"));                                          // 35
        expectNext(putJson("/api/meals/1/items", "{\"menu_item_ids\":[1,2]}"));   // 36
        expectNext(get("/api/meals/unlogged?meal_type=breakfast"));               // 37

        // Editing a meal that is not confirmed yet (resident 2, breakfast = meal 4)
        expectNext(putJson("/api/meals/4/items", "{\"menu_item_ids\":[9,11,17]}")); // 38

        expectNext(postJson("/api/residents/1/weight", "{\"weight_kg\": 71.5}")); // 39
        expectNext(postJson("/api/residents/1/weight", "{\"weight_kg\": 72.0}")); // 40
        expectNext(get("/api/residents/1/weight"));                               // 41
        expectNext(postJson("/api/residents/1/supplements", "{\"1\": 2, \"3\": 1}")); // 42
        expectNext(get("/api/residents/1/supplements"));                          // 43
        expectNext(get("/api/residents/1/intake-history"));                       // 44

        // ---------- demo reset routes ----------
        expectNext(post("/api/dev/reset-meal?resident_id=1&meal_type=breakfast")); // 45
        expectNext(post("/api/dev/reset-weight"));                                // 46
        expectNext(post("/api/dev/reset-supplements"));                           // 47

        assertThat(number).as("requests replayed").isEqualTo(47);
        assertThat(problems).as("differences from the Python recordings").isEmpty();
    }

    // A plain GET returning the body text, for building the confirm request.
    private String fetch(String path) throws Exception {
        return http.send(get(path).build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).body();
    }
}
