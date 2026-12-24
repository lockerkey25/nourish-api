package com.nourish.ai;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import com.nourish.NourishProperties;
import com.nourish.meal.MenuItem;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.Duration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * The real AI. Calls Gemini's generateContent REST API to compare tray photos and review
 * nutrition. Ported from legacy-python/app/gemini.py.
 *
 * Order of attempts: primary model, then fallback model, then (for tray analysis) a cached
 * answer for identical photos. The AI only describes what it sees; AnalysisBuilder and DietRules
 * decide what is flagged, and staff confirm every estimate.
 */
public class GeminiVision implements Vision {

    private static final Logger log = LoggerFactory.getLogger(GeminiVision.class);

    private final NourishProperties.Gemini cfg;
    private final String thinkingLevel;
    private final RestClient http;
    private final ObjectMapper json = new ObjectMapper();
    private final Path cacheDir;

    private static final String TRAY_PROMPT = """
            You are assisting nursing staff in a long-term care facility by estimating meal intake.
            Accuracy matters: these estimates are used to spot residents who are not eating enough.

            You get two photos of the SAME meal tray:
              Photo 1 = BEFORE the resident ate.
              Photo 2 = AFTER the resident ate.

            The kitchen says these items were served (id: name, food group):
            %s

            Work in this order:

            1. INVENTORY. Look only at BEFORE. In before_inventory, list every food, drink and condiment
               you can see and where it is (e.g. "scrambled eggs, left compartment, about 1 cup").
               The kitchen list can be wrong. Trust the photo, not the list.

            2. MATCH. For each served id, decide if it is actually in BEFORE.
               - Match by appearance, not exact wording (e.g. "Sliced banana" matches banana pieces).
               - If it is NOT in BEFORE: visible_in_before=false, percent_eaten=0, confidence=low.
                 Do not guess an amount for food that was never there.

            3. COMPARE. For each item that is present, describe it in BEFORE and in AFTER, then estimate
               percent_eaten = portion gone. Use the same item in both photos as its own reference:
                 0 = untouched, 25 = a quarter gone, 50 = about half, 75 = small amount left, 100 = nothing left.
               Use multiples of 5.
               - Liquids: compare the fill line in the cup, not the cup itself.
               - Food pushed around, spread out or mashed is NOT eaten.
               - Hidden food (under a napkin or lid, or out of frame) is NOT eaten: lower confidence instead.
               - Empty wrappers, peels and bones are leftovers, not food.
               - confidence=high only when the item is clearly visible in both photos.

            4. EXTRAS. Every food, drink or condiment in BEFORE that is not in the served list goes in
               extra_items with its own percent_eaten (salt packets and sauces count).

            Also report same_tray (false if the photos clearly show different trays), image quality for
            each photo, and notes (one or two short factual sentences about what was left).

            Describe only what is visible. Do not give medical advice or diagnoses.
            Return one entry in "items" for every served id, using exactly those ids.

            Return ONLY a JSON object with this exact shape (no markdown, no extra text):
            {"before_inventory": string, "same_tray": boolean,
             "before_quality": "ok"|"blurry"|"partial"|"too_dark"|"not_food",
             "after_quality": "ok"|"blurry"|"partial"|"too_dark"|"not_food",
             "items": [{"menu_item_id": int, "visible_in_before": boolean,
                        "before_description": string, "after_description": string,
                        "percent_eaten": int, "confidence": "high"|"medium"|"low",
                        "observation": string}],
             "extra_items": [{"name": string, "food_group": string,
                        "percent_eaten": int, "confidence": "high"|"medium"|"low"}],
             "notes": string}""";

    private static final String BEFORE_PROMPT = """
            You are assisting nursing staff in a long-term care facility.
            You are given a single photo of a meal tray BEFORE the resident eats.

            The kitchen says these items were served (id: name, food group):
            %s

            1. INVENTORY. List every food, drink and condiment you can see and where it is.
            2. MATCH. For each served id, decide if it is actually visible in the photo.
               - Match by appearance, not exact wording.
               - Set visible=true if you can see it, false if you cannot.
            3. EXTRAS. Every food, drink or condiment visible that is NOT in the served list goes in extra_items.

            Also report image quality.
            Describe only what is visible. Do not give medical advice or diagnoses.
            Return one entry in "items" for every served id, using exactly those ids.

            Return ONLY a JSON object with this exact shape (no markdown, no extra text):
            {"inventory": string, "quality": "ok"|"blurry"|"partial"|"too_dark"|"not_food",
             "items": [{"menu_item_id": int, "visible": boolean, "description": string,
                        "confidence": "high"|"medium"|"low"}],
             "extra_items": [string]}""";

    private static final String HEALTH_PROMPT = """
            You are assisting nursing-home care staff by reviewing a resident's
            30-day nutrition summary. You are NOT giving a diagnosis - you flag patterns that a
            doctor or dietitian should review, and suggest practical next steps.

            Resident profile:
            %s

            30-day average daily intake (meals + supplements) vs recommended target range:
            %s

            Other signals:
            %s

            Based ONLY on the nutrient patterns and profile above, produce a JSON object. Flag
            conditions worth a doctor's check (e.g. Osteoporosis, Sarcopenia, Anemia, Malnutrition,
            Vitamin D deficiency, Vitamin B12 deficiency, Dehydration). Link every flag to the data.
            Do not invent lab values. This is decision support for staff, not a medical diagnosis.

            Return ONLY a JSON object with this exact shape (no markdown, no extra text):
            {"flags": [{"condition": string, "severity": "high"|"medium", "reason": string}],
             "recommendations": [{"action": string, "detail": string}],
             "menu_suggestions": [string],
             "summary": string}""";

    GeminiVision(NourishProperties props) {
        this.cfg = props.gemini();
        this.thinkingLevel = cfg.thinkingLevel();
        this.cacheDir = Path.of(cfg.cacheDir() == null || cfg.cacheDir().isBlank() ? "cache" : cfg.cacheDir());
        // Gemini 3.x "thinking" models can take 30-90s to respond, especially for image
        // analysis. Give the client a generous read timeout so slow-but-valid answers aren't
        // dropped as failures (the default is far too short for this).
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(15));
        requestFactory.setReadTimeout(Duration.ofSeconds(120));
        this.http = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(cfg.baseUrl())
                .build();
    }

    // The distinct models to try, in order: primary then fallback.
    private List<String> models() {
        LinkedHashSet<String> m = new LinkedHashSet<>();
        if (cfg.model() != null && !cfg.model().isBlank()) m.add(cfg.model());
        if (cfg.fallbackModel() != null && !cfg.fallbackModel().isBlank()) m.add(cfg.fallbackModel());
        return new ArrayList<>(m);
    }

    // ---------- tray analysis ----------

    @Override
    public AnalysisResult analyzeTray(int mealId, List<MenuItem> servedItems, byte[] before, byte[] after) {
        String menu = menuList(servedItems);
        String prompt = TRAY_PROMPT.formatted(menu);
        String cacheKey = cacheKey(mealId, before, after);

        List<String> errors = new ArrayList<>();
        for (String model : models()) {
            try {
                ObjectNode body = baseRequest(0.0);
                ArrayNode parts = body.withArray("contents").addObject().putArray("parts");
                parts.addObject().put("text", prompt);
                parts.addObject().put("text", "Photo 1 (BEFORE):");
                addImage(parts, before);
                parts.addObject().put("text", "Photo 2 (AFTER):");
                addImage(parts, after);

                JsonNode parsed = callAndParse(model, body);
                TrayAnalysis analysis = toTrayAnalysis(parsed);
                cacheWrite(cacheKey, parsed);
                return new AnalysisResult(analysis, "gemini", model);
            } catch (Exception e) {
                log.warn("Gemini model {} failed: {}", model, e.toString());
                errors.add(model + ": " + e.getClass().getSimpleName());
            }
        }

        JsonNode cached = cacheRead(cacheKey);
        if (cached != null) {
            return new AnalysisResult(toTrayAnalysis(cached), "cache", "cache");
        }
        throw new AnalysisUnavailableException(String.join("; ", errors));
    }

    // ---------- before-only check ----------

    @Override
    public BeforeCheck checkBefore(List<MenuItem> servedItems, byte[] before) {
        String menu = menuList(servedItems);
        String prompt = BEFORE_PROMPT.formatted(menu);

        List<String> errors = new ArrayList<>();
        for (String model : models()) {
            try {
                ObjectNode body = baseRequest(0.0);
                ArrayNode parts = body.withArray("contents").addObject().putArray("parts");
                parts.addObject().put("text", prompt);
                parts.addObject().put("text", "Tray photo (BEFORE):");
                addImage(parts, before);

                JsonNode parsed = callAndParse(model, body);
                return toBeforeCheck(parsed);
            } catch (Exception e) {
                log.warn("Gemini before-check model {} failed: {}", model, e.toString());
                errors.add(model + ": " + e.getClass().getSimpleName());
            }
        }
        throw new AnalysisUnavailableException(String.join("; ", errors));
    }

    // ---------- health assessment ----------

    @Override
    public HealthAssessment assessHealth(String profile, String nutrients, String signals) {
        String prompt = HEALTH_PROMPT.formatted(profile, nutrients, signals);

        List<String> errors = new ArrayList<>();
        for (String model : models()) {
            try {
                ObjectNode body = baseRequest(0.2);
                body.withArray("contents").addObject().putArray("parts").addObject().put("text", prompt);
                JsonNode parsed = callAndParse(model, body);
                return toHealthAssessment(parsed);
            } catch (Exception e) {
                log.warn("Gemini health assessment model {} failed: {}", model, e.toString());
                errors.add(model + ": " + e.getClass().getSimpleName());
            }
        }
        throw new AnalysisUnavailableException(String.join("; ", errors));
    }

    // ---------- HTTP + JSON plumbing ----------

    private ObjectNode baseRequest(double temperature) {
        ObjectNode body = json.createObjectNode();
        body.putArray("contents");
        ObjectNode gen = body.putObject("generationConfig");
        gen.put("responseMimeType", "application/json");
        gen.put("temperature", temperature);
        return body;
    }

    private void addImage(ArrayNode parts, byte[] image) {
        ObjectNode inline = parts.addObject().putObject("inline_data");
        inline.put("mime_type", "image/jpeg");
        inline.put("data", Base64.getEncoder().encodeToString(image));
    }

    /** POSTs to Gemini and extracts the model's JSON object from the response. */
    private JsonNode callAndParse(String model, ObjectNode body) throws Exception {
        String path = "/models/" + model + ":generateContent?key=" + cfg.apiKey();
        String responseText = http.post()
                .uri(path)
                .header("Content-Type", "application/json")
                .body(json.writeValueAsString(body))
                .retrieve()
                .body(String.class);

        JsonNode root = json.readTree(responseText);
        JsonNode text = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
        if (text.isMissingNode() || text.asText().isBlank()) {
            throw new AnalysisUnavailableException("empty response from Gemini");
        }
        // The model returns a JSON string (responseMimeType=application/json) that we parse again.
        return json.readTree(text.asText());
    }

    private String menuList(List<MenuItem> items) {
        StringBuilder sb = new StringBuilder();
        for (MenuItem it : items) {
            sb.append("  ").append(it.id()).append(": ").append(it.name())
              .append(" (").append(it.foodGroup()).append(")\n");
        }
        return sb.toString();
    }

    // ---------- response mapping (snake_case JSON -> Java records) ----------

    private TrayAnalysis toTrayAnalysis(JsonNode n) {
        requireList(n, "items");
        List<ItemEstimate> items = new ArrayList<>();
        for (JsonNode it : n.path("items")) {
            // No answer is not "0% eaten". Leaving the item out makes AnalysisBuilder ask staff for it.
            if (!it.path("percent_eaten").isNumber() || !it.path("visible_in_before").isBoolean()) {
                continue;
            }
            items.add(new ItemEstimate(
                    it.path("menu_item_id").asInt(),
                    it.path("visible_in_before").asBoolean(false),
                    it.path("before_description").asText(""),
                    it.path("after_description").asText(""),
                    it.path("percent_eaten").asInt(0),
                    confidence(it.path("confidence").asText("low")),
                    it.path("observation").asText("")));
        }
        List<ExtraItem> extras = new ArrayList<>();
        for (JsonNode e : n.path("extra_items")) {
            extras.add(new ExtraItem(
                    e.path("name").asText(""),
                    e.path("food_group").asText("other"),
                    e.path("percent_eaten").asInt(0),
                    confidence(e.path("confidence").asText("low"))));
        }
        return new TrayAnalysis(
                n.path("before_inventory").asText(""),
                n.path("same_tray").asBoolean(false),
                imageQuality(n.path("before_quality").asText("")),
                imageQuality(n.path("after_quality").asText("")),
                items, extras,
                n.path("notes").asText(""));
    }

    private BeforeCheck toBeforeCheck(JsonNode n) {
        requireList(n, "items");
        List<BeforeItemCheck> items = new ArrayList<>();
        for (JsonNode it : n.path("items")) {
            items.add(new BeforeItemCheck(
                    it.path("menu_item_id").asInt(),
                    it.path("visible").asBoolean(false),
                    it.path("description").asText(""),
                    confidence(it.path("confidence").asText("low"))));
        }
        List<String> extras = new ArrayList<>();
        for (JsonNode e : n.path("extra_items")) extras.add(e.asText());
        return new BeforeCheck(
                n.path("inventory").asText(""),
                imageQuality(n.path("quality").asText("")),
                items, extras);
    }

    private HealthAssessment toHealthAssessment(JsonNode n) {
        requireList(n, "flags"); // an empty list means "nothing to flag"; no list means no answer
        if (n.path("summary").asText("").isBlank()) {
            throw new AnalysisUnavailableException("incomplete response from Gemini: no summary");
        }
        List<HealthAssessment.Flag> flags = new ArrayList<>();
        for (JsonNode f : n.path("flags")) {
            flags.add(new HealthAssessment.Flag(
                    f.path("condition").asText(""),
                    f.path("severity").asText("medium"),
                    f.path("reason").asText("")));
        }
        List<HealthAssessment.Recommendation> recs = new ArrayList<>();
        for (JsonNode r : n.path("recommendations")) {
            recs.add(new HealthAssessment.Recommendation(
                    r.path("action").asText(""),
                    r.path("detail").asText("")));
        }
        List<String> menu = new ArrayList<>();
        for (JsonNode m : n.path("menu_suggestions")) menu.add(m.asText());
        return new HealthAssessment(flags, recs, menu, n.path("summary").asText(""));
    }

    // Throwing makes the caller try the fallback model, and nothing incomplete gets cached.
    private static void requireList(JsonNode n, String field) {
        if (!n.path(field).isArray()) {
            throw new AnalysisUnavailableException("incomplete response from Gemini: no " + field);
        }
    }

    private Confidence confidence(String s) {
        return switch (s == null ? "" : s.toLowerCase(Locale.ROOT)) {
            case "high" -> Confidence.HIGH;
            case "medium" -> Confidence.MEDIUM;
            default -> Confidence.LOW;
        };
    }

    private ImageQuality imageQuality(String s) {
        return switch (s == null ? "" : s.toLowerCase(Locale.ROOT)) {
            case "blurry" -> ImageQuality.BLURRY;
            case "partial" -> ImageQuality.PARTIAL;
            case "too_dark" -> ImageQuality.TOO_DARK;
            case "not_food" -> ImageQuality.NOT_FOOD;
            case "ok" -> ImageQuality.OK;
            default -> ImageQuality.UNKNOWN;
        };
    }

    // ---------- cache (fallback for identical photos when Gemini is down) ----------

    private String cacheKey(int mealId, byte[] before, byte[] after) {
        try {
            MessageDigest outer = MessageDigest.getInstance("SHA-256");
            outer.update(sha256(String.valueOf(mealId).getBytes(StandardCharsets.UTF_8)));
            outer.update(sha256(before));
            outer.update(sha256(after));
            return hex(outer.digest());
        } catch (Exception e) {
            return String.valueOf(mealId);
        }
    }

    private byte[] sha256(byte[] data) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(data);
    }

    private String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private void cacheWrite(String key, JsonNode parsed) {
        try {
            Files.createDirectories(cacheDir);
            Files.writeString(cacheDir.resolve(key + ".json"), json.writeValueAsString(parsed));
        } catch (Exception e) {
            log.warn("Could not write Gemini cache {}: {}", key, e.toString());
        }
    }

    private JsonNode cacheRead(String key) {
        try {
            Path p = cacheDir.resolve(key + ".json");
            if (!Files.exists(p)) return null;
            return json.readTree(Files.readString(p));
        } catch (Exception e) {
            return null;
        }
    }
}
