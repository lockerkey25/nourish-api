package com.nourish.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.nourish.contract.ApiTest;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** The photo routes, in mock mode: the same fake estimate every time, with no call to Gemini. */
class AnalysisRoutesTest extends ApiTest {

    @Autowired
    JdbcTemplate jdbc;

    // Two 64x64 photos, as the recording script used: white before, grey after.
    private static byte[] photo(Color colour) throws Exception {
        var image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(colour);
        g.fillRect(0, 0, 64, 64);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", out);
        return out.toByteArray();
    }

    private static MockMultipartFile file(String name, byte[] content) {
        return new MockMultipartFile(name, name + ".jpg", "image/jpeg", content);
    }

    private static MockMultipartHttpServletRequestBuilder upload(String path, MockMultipartFile... files) {
        MockMultipartHttpServletRequestBuilder request = multipart(path);
        for (MockMultipartFile f : files) {
            request.file(f);
        }
        return request;
    }

    // ---- check-before ----

    @Test
    @Transactional
    void checkBeforeWithAGoodPhoto() throws Exception {
        check(30, upload("/api/meals/1/check-before", file("before", photo(Color.WHITE)))); // 30-check-before.json
    }

    @Test
    @Transactional
    void checkBeforeWithSomethingThatIsNotAPhoto() throws Exception {
        check(31, upload("/api/meals/1/check-before", file("before", "not an image\n".getBytes()))); // 31
    }

    @Test
    @Transactional
    void checkBeforeWithoutAPhotoIsRejected() throws Exception {
        assertThat(mvc.perform(upload("/api/meals/1/check-before")).andReturn().getResponse().getStatus()).isEqualTo(422);
    }

    @Test
    @Transactional
    void checkBeforeOnAnUnknownMeal() throws Exception {
        var response = mvc.perform(upload("/api/meals/999999/check-before", file("before", photo(Color.WHITE)))).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentAsString()).isEqualTo("{\"detail\":\"meal not found\"}");
    }

    // ---- analyze ----

    // analysis_id comes from a counter that every test shares, so it is ignored here.
    // The full replay of all recordings, on a fresh database, checks it too.
    @Test
    @Transactional
    void analyzeTwoPhotos() throws Exception {
        checkIgnoring(32, upload("/api/meals/1/analyze", file("before", photo(Color.WHITE)), file("after", photo(Color.GRAY))),
                "analysis_id"); // 32-analyze.json
    }

    @Test
    @Transactional
    void analyzeWithABadPhoto() throws Exception {
        check(33, upload("/api/meals/1/analyze", file("before", "not an image\n".getBytes()), file("after", photo(Color.GRAY)))); // 33
    }

    @Test
    @Transactional
    void analyzeWithoutPhotosIsRejected() throws Exception {
        check(29, post("/api/meals/1/analyze")); // 29-err-analyze-missing-files.json (status only)
    }

    // The AI's raw answer is kept for audit.
    @Test
    @Transactional
    void analyzeSavesTheRawAnswer() throws Exception {
        int before = jdbc.queryForObject("SELECT COUNT(*) FROM meal_analyses", Integer.class);

        mvc.perform(upload("/api/meals/1/analyze", file("before", photo(Color.WHITE)), file("after", photo(Color.GRAY))));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM meal_analyses", Integer.class)).isEqualTo(before + 1);
        assertThat(jdbc.queryForObject("SELECT source FROM meal_analyses ORDER BY id DESC LIMIT 1", String.class)).isEqualTo("mock");
    }

    // The real flow: analyze, then staff confirm with the analysis_id. The recorded confirm answer
    // (adjusted_items 7, 6, 5) only comes out if the saved answer is read back correctly.
    @Test
    @Transactional
    void analyzeThenConfirmGivesTheRecordedAnswer() throws Exception {
        var analyzed = mvc.perform(upload("/api/meals/1/analyze", file("before", photo(Color.WHITE)), file("after", photo(Color.GRAY))))
                .andReturn().getResponse().getContentAsString();
        int analysisId = JsonMapper.builder().build().readTree(analyzed).get("analysis_id").asInt();
        String body = """
                {"analysis_id": %d, "items": [
                  {"menu_item_id": 7, "percent_eaten": 100}, {"menu_item_id": 6, "percent_eaten": 50},
                  {"menu_item_id": 10, "percent_eaten": 25}, {"menu_item_id": 5, "percent_eaten": 0}]}
                """.formatted(analysisId);

        check(34, post("/api/meals/1/confirm").contentType(MediaType.APPLICATION_JSON).content(body)); // 34-confirm.json
    }
}
