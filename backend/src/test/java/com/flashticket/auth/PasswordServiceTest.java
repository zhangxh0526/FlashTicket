package com.flashticket.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordServiceTest {

    @Test
    void hashDoesNotExposePlaintextAndMatchesPassword() {
        PasswordService service = new PasswordService();

        String hash = service.hash("correct-password");

        assertThat(hash).isNotBlank();
        assertThat(hash).isNotEqualTo("correct-password");
        assertThat(service.matches("correct-password", hash)).isTrue();
        assertThat(service.matches("wrong-password", hash)).isFalse();
    }
}
