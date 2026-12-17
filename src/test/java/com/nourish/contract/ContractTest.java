package com.nourish.contract;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Checks the judge itself: it must accept the same answer and reject a different one. */
class ContractTest {

    private static Contract.Recorded recorded(int status, String body) {
        return new Contract.Recorded("test", status, Contract.parse(body));
    }

    @Test
    void keyOrderAndWholeNumberFormatDoNotMatter() {
        var expected = recorded(200, "{\"a\": 2000, \"b\": [1, 2]}");

        assertThat(Contract.differences(expected, 200, "{\"b\": [1, 2.0], \"a\": 2000.0}")).isEmpty();
    }

    @Test
    void aDifferentValueIsReportedWithItsPath() {
        var expected = recorded(200, "{\"a\": {\"b\": 1.5}}");

        assertThat(Contract.differences(expected, 200, "{\"a\": {\"b\": 1.6}}"))
                .containsExactly("$.a.b: expected 1.5 but was 1.6");
    }

    @Test
    void aMissingOrExtraFieldIsReported() {
        var expected = recorded(200, "{\"a\": 1}");

        assertThat(Contract.differences(expected, 200, "{\"b\": 1}"))
                .containsExactlyInAnyOrder("$.a: missing", "$.b: not expected");
    }

    @Test
    void arraysAreCheckedInOrder() {
        assertThat(Contract.differences(recorded(200, "[1, 2]"), 200, "[2, 1]")).isNotEmpty();
    }

    @Test
    void aDifferentStatusFailsEvenIfTheBodyMatches() {
        assertThat(Contract.differences(recorded(404, "{\"detail\": \"x\"}"), 200, "{\"detail\": \"x\"}"))
                .containsExactly("status: expected 404 but was 200");
    }

    @Test
    void aHandWrittenErrorMustHaveTheSameText() {
        var expected = recorded(404, "{\"detail\": \"resident not found\"}");

        assertThat(Contract.differences(expected, 404, "{\"detail\": \"resident not found\"}")).isEmpty();
        assertThat(Contract.differences(expected, 404, "{\"detail\": \"nope\"}")).isNotEmpty();
    }

    @Test
    void aFrameworkValidationErrorOnlyNeedsTheSameStatus() {
        var expected = recorded(422, "{\"detail\": [{\"loc\": [\"body\"], \"msg\": \"Field required\"}]}");

        assertThat(Contract.differences(expected, 422, "{\"detail\": [{\"msg\": \"anything\"}]}")).isEmpty();
        assertThat(Contract.differences(expected, 400, "{}")).isNotEmpty();
    }

    @Test
    void loadsARecordedFileByItsNumber() {
        var health = Contract.load(1);

        assertThat(health.file()).isEqualTo("01-health.json");
        assertThat(health.status()).isEqualTo(200);
        assertThat(health.body().get("mode").asString()).isEqualTo("mock");
    }
}
