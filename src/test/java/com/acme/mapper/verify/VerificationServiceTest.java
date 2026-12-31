package com.acme.mapper.verify;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Test;

class VerificationServiceTest {

    @Test
    void canonicalFormIgnoresKeyAndArrayOrder() {
        Document a = new Document("x", 1).append("items", List.of(new Document("q", 1), new Document("q", 2)));
        Document b = new Document("items", List.of(new Document("q", 2), new Document("q", 1))).append("x", 1);
        assertThat(VerificationService.canonical(a)).isEqualTo(VerificationService.canonical(b));
    }

    @Test
    void canonicalFormDetectsDifferentValues() {
        Document a = new Document("items", List.of(new Document("q", 1)));
        Document b = new Document("items", List.of(new Document("q", 3)));
        assertThat(VerificationService.canonical(a)).isNotEqualTo(VerificationService.canonical(b));
    }
}
