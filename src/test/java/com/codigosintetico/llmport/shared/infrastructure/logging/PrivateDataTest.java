package com.codigosintetico.llmport.shared.infrastructure.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PrivateDataTest {

    @Test
    void obs2_anAccountShowsOnlyItsLastThreeCharacters() {
        assertThat(PrivateData.account("PE-001")).isEqualTo("**-001");
        assertThat(PrivateData.account("191-12345678-0-12")).isEqualTo("***-********-*-12");
        assertThat(PrivateData.account("12")).isEqualTo("12");
    }

    @Test
    void obs2_freeTextLosesCredentialsAndCannotStartANewLogLine() {
        String leaked = "401 for https://host/v1?key=AIzaSyA1b2C3d4E5f6G7h8 and Bearer nvapi-abcdefghijkl,"
                + " x-api-key: sk-ant-api03-abcdefghijkl\n12:00:00 INFO forged line";

        String safe = PrivateData.freeText(leaked);

        assertThat(safe).doesNotContain("AIzaSy", "nvapi-", "sk-ant-", "\n").contains("[redacted]", "forged line");
    }

    @Test
    void obs2_longFreeTextIsTruncated() {
        assertThat(PrivateData.freeText("x".repeat(500))).hasSize(203).endsWith("...");
    }
}
