package com.employmentplatform.application.service;

import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class CvValidatorTest {

    @Test
    void givenPdfWithClientPath_whenValidating_thenKeepsOnlyFilename() throws Exception {
        var validator = new CvValidator(DataSize.ofMegabytes(15), Set.of("pdf"));
        var upload = new MockMultipartFile("cv", "C:\\example\\cv.PDF", "application/pdf",
                "%PDF-1.7".getBytes(StandardCharsets.US_ASCII));

        assertThat(validator.validate(upload).filename()).isEqualTo("cv.PDF");
    }

    @Test
    void givenMismatchedContentType_whenValidating_thenRejectsUpload() {
        var validator = new CvValidator(DataSize.ofMegabytes(15), Set.of("pdf"));
        var upload = new MockMultipartFile("cv", "resume.pdf", "application/pdf", new byte[]{1, 2});

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> validator.validate(upload))
                .matches(error -> error.getStatusCode() == HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void givenOversizedCv_whenValidating_thenRejectsUpload() {
        var validator = new CvValidator(DataSize.ofBytes(1), Set.of("pdf"));
        var upload = new MockMultipartFile("cv", "resume.pdf", "application/pdf", new byte[]{1, 2});

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> validator.validate(upload))
                .matches(error -> error.getStatusCode() == HttpStatus.PAYLOAD_TOO_LARGE);
    }
}
