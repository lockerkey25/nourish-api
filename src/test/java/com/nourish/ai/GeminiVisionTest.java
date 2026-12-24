package com.nourish.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nourish.NourishProperties;
import com.nourish.meal.MenuItem;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for GeminiVision against a fake local HTTP server standing in for the real Gemini
 * API - no network calls, no API key, deterministic. Exercises the real request/response code
 * path: request construction, JSON mapping, model fallback, and the on-disk cache fallback for
 * tray analysis.
 */
class GeminiVisionTest {

    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
    }

    // ---------- helpers ----------

    private HttpServer startServer(HttpExchangeHandler handler) throws IOException {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/", exchange -> {
            try {
                handler.handle(exchange);
            } finally {
                exchange.close();
            }
        });
        s.start();
        this.server = s;
        return s;
    }

    private interface HttpExchangeHandler {
        void handle(HttpExchange exchange) throws IOException;
    }

    private void respondGeminiText(HttpExchange exchange, String innerJson) throws IOException {
        // Use a real JSON writer instead of hand-escaping, so embedded newlines/quotes in the
        // text blocks above are encoded correctly (raw control characters are not valid inside
        // a JSON string value).
        tools.jackson.databind.json.JsonMapper mapper = tools.jackson.databind.json.JsonMapper.builder().build();
        var envelope = mapper.createObjectNode();
        envelope.withArray("candidates").addObject().putObject("content")
                .putArray("parts").addObject().put("text", innerJson);
        byte[] bytes = mapper.writeValueAsString(envelope).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void respondServerError(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(500, -1);
    }

    private GeminiVision visionPointingAt(HttpServer s, java.nio.file.Path cacheDir) {
        NourishProperties.Gemini gemini = new NourishProperties.Gemini(
                "test-api-key", "model-primary", "model-fallback", "MEDIUM",
                "http://127.0.0.1:" + s.getAddress().getPort(), cacheDir.toString());
        NourishProperties props = new NourishProperties("live", null, false, gemini);
        return newGeminiVision(props);
    }

    // GeminiVision's constructor is package-private; this test lives in the same package.
    private GeminiVision newGeminiVision(NourishProperties props) {
        return new GeminiVision(props);
    }

    private MenuItem menuItem(int id, String name) {
        return new MenuItem(id, name, "grain", "regular", List.of(),
                200, 5, 2, 0, 1, 50, 100, 3, 0, 0, 0, null, null);
    }

    // ---------- analyzeTray ----------

    @Test
    void analyzeTrayParsesASuccessfulResponse(@TempDir java.nio.file.Path cacheDir) throws Exception {
        String inner = """
                {"before_inventory":"toast and juice","same_tray":true,
                 "before_quality":"ok","after_quality":"ok",
                 "items":[{"menu_item_id":1,"visible_in_before":true,
                           "before_description":"full slice","after_description":"half eaten",
                           "percent_eaten":50,"confidence":"high","observation":"half the toast is gone"}],
                 "extra_items":[],"notes":"resident ate about half"}""";
        HttpServer s = startServer(exchange -> respondGeminiText(exchange, inner));

        GeminiVision vision = visionPointingAt(s, cacheDir);
        AnalysisResult result = vision.analyzeTray(1, List.of(menuItem(1, "Toast")),
                "before".getBytes(StandardCharsets.UTF_8), "after".getBytes(StandardCharsets.UTF_8));

        assertThat(result.source()).isEqualTo("gemini");
        assertThat(result.model()).isEqualTo("model-primary");
        assertThat(result.analysis().sameTray()).isTrue();
        assertThat(result.analysis().items()).hasSize(1);
        assertThat(result.analysis().items().get(0).percentEaten()).isEqualTo(50);
        assertThat(result.analysis().items().get(0).confidence()).isEqualTo(Confidence.HIGH);
        assertThat(result.analysis().notes()).isEqualTo("resident ate about half");
    }

    @Test
    void analyzeTrayFallsBackToTheSecondModelWhenThePrimaryFails(@TempDir java.nio.file.Path cacheDir) throws Exception {
        String inner = """
                {"before_inventory":"x","same_tray":true,"before_quality":"ok","after_quality":"ok",
                 "items":[],"extra_items":[],"notes":"n"}""";
        HttpServer s = startServer(exchange -> {
            if (exchange.getRequestURI().getPath().contains("model-primary")) {
                respondServerError(exchange);
            } else {
                respondGeminiText(exchange, inner);
            }
        });

        GeminiVision vision = visionPointingAt(s, cacheDir);
        AnalysisResult result = vision.analyzeTray(2, List.of(),
                "b".getBytes(StandardCharsets.UTF_8), "a".getBytes(StandardCharsets.UTF_8));

        assertThat(result.source()).isEqualTo("gemini");
        assertThat(result.model()).isEqualTo("model-fallback");
    }

    @Test
    void analyzeTrayFallsBackToTheCacheWhenBothModelsFail(@TempDir java.nio.file.Path cacheDir) throws Exception {
        String inner = """
                {"before_inventory":"cached answer","same_tray":true,"before_quality":"ok","after_quality":"ok",
                 "items":[],"extra_items":[],"notes":"n"}""";
        byte[] before = "before-bytes".getBytes(StandardCharsets.UTF_8);
        byte[] after = "after-bytes".getBytes(StandardCharsets.UTF_8);

        // First call succeeds and writes the cache for this exact meal id + photos.
        HttpServer working = startServer(exchange -> respondGeminiText(exchange, inner));
        GeminiVision firstCall = visionPointingAt(working, cacheDir);
        AnalysisResult first = firstCall.analyzeTray(3, List.of(), before, after);
        assertThat(first.source()).isEqualTo("gemini");
        working.stop(0);

        // Second call: both models fail (server replaced with one that always 500s), but the
        // identical meal id + photos should resolve from the cache written above.
        HttpServer broken = startServer(this::respondServerError);
        GeminiVision secondCall = visionPointingAt(broken, cacheDir);
        AnalysisResult second = secondCall.analyzeTray(3, List.of(), before, after);

        assertThat(second.source()).isEqualTo("cache");
        assertThat(second.analysis().beforeInventory()).isEqualTo("cached answer");
    }

    @Test
    void analyzeTrayThrowsWhenBothModelsFailAndThereIsNoCache(@TempDir java.nio.file.Path cacheDir) throws Exception {
        HttpServer s = startServer(this::respondServerError);
        GeminiVision vision = visionPointingAt(s, cacheDir);

        assertThatThrownBy(() -> vision.analyzeTray(4, List.of(),
                "x".getBytes(StandardCharsets.UTF_8), "y".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(AnalysisUnavailableException.class);
    }

    // ---------- checkBefore ----------

    @Test
    void checkBeforeParsesASuccessfulResponse(@TempDir java.nio.file.Path cacheDir) throws Exception {
        String inner = """
                {"inventory":"oatmeal and milk","quality":"ok",
                 "items":[{"menu_item_id":5,"visible":true,"description":"bowl of oatmeal","confidence":"medium"}],
                 "extra_items":["salt packet"]}""";
        HttpServer s = startServer(exchange -> respondGeminiText(exchange, inner));

        GeminiVision vision = visionPointingAt(s, cacheDir);
        BeforeCheck result = vision.checkBefore(List.of(menuItem(5, "Oatmeal")), "photo".getBytes(StandardCharsets.UTF_8));

        assertThat(result.inventory()).isEqualTo("oatmeal and milk");
        assertThat(result.quality()).isEqualTo(ImageQuality.OK);
        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).confidence()).isEqualTo(Confidence.MEDIUM);
        assertThat(result.extraItems()).containsExactly("salt packet");
    }

    // ---------- assessHealth ----------

    @Test
    void assessHealthParsesFlagsAndRecommendations(@TempDir java.nio.file.Path cacheDir) throws Exception {
        String inner = """
                {"flags":[{"condition":"Anemia","severity":"medium","reason":"low iron intake"}],
                 "recommendations":[{"action":"Order ferritin test","detail":"confirm iron deficiency"}],
                 "menu_suggestions":["Spinach"],"summary":"Iron intake is below target."}""";
        HttpServer s = startServer(exchange -> respondGeminiText(exchange, inner));

        GeminiVision vision = visionPointingAt(s, cacheDir);
        HealthAssessment result = vision.assessHealth("profile", "nutrients", "signals");

        assertThat(result.flags()).hasSize(1);
        assertThat(result.flags().get(0).condition()).isEqualTo("Anemia");
        assertThat(result.recommendations()).hasSize(1);
        assertThat(result.menuSuggestions()).containsExactly("Spinach");
        assertThat(result.summary()).isEqualTo("Iron intake is below target.");
    }

    // ---------- incomplete replies: never fill a gap with a reassuring value ----------

    @Test
    void anItemWithoutAPercentIsLeftOutNotCountedAsZero(@TempDir java.nio.file.Path cacheDir) throws Exception {
        String inner = """
                {"same_tray":true,"before_quality":"ok","after_quality":"ok",
                 "items":[{"menu_item_id":1,"visible_in_before":true,"confidence":"high"}],
                 "extra_items":[]}""";

        assertThat(analyze(inner, cacheDir).items()).isEmpty();
    }

    @Test
    void missingChecksAreTreatedAsProblems(@TempDir java.nio.file.Path cacheDir) throws Exception {
        TrayAnalysis analysis = analyze("""
                {"items":[],"extra_items":[]}""", cacheDir);

        assertThat(analysis.sameTray()).isFalse();
        assertThat(analysis.beforeQuality()).isEqualTo(ImageQuality.UNKNOWN);
        assertThat(analysis.afterQuality()).isEqualTo(ImageQuality.UNKNOWN);
    }

    @Test
    void aReplyWithNoItemListIsAFailure(@TempDir java.nio.file.Path cacheDir) throws Exception {
        assertThatThrownBy(() -> analyze("{}", cacheDir)).isInstanceOf(AnalysisUnavailableException.class);
    }

    @Test
    void anEmptyHealthReplyIsAFailureNotAnAllClear(@TempDir java.nio.file.Path cacheDir) throws Exception {
        HttpServer s = startServer(exchange -> respondGeminiText(exchange, "{}"));
        GeminiVision vision = visionPointingAt(s, cacheDir);

        assertThatThrownBy(() -> vision.assessHealth("profile", "nutrients", "signals"))
                .isInstanceOf(AnalysisUnavailableException.class);
    }

    private TrayAnalysis analyze(String reply, java.nio.file.Path cacheDir) throws Exception {
        HttpServer s = startServer(exchange -> respondGeminiText(exchange, reply));
        return visionPointingAt(s, cacheDir)
                .analyzeTray(1, List.of(menuItem(1, "Toast")), new byte[] {1}, new byte[] {2})
                .analysis();
    }
}
