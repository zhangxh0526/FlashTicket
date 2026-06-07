package com.flashticket.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import com.flashticket.ticket.dto.TripCreateRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TripCreateRequestValidationTest {

    private static final Instant DEPART_AT = Instant.parse("2026-06-08T08:00:00Z");
    private static final Instant ARRIVE_AT = Instant.parse("2026-06-08T10:30:00Z");

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsMissingTotalQuantity() {
        TripCreateRequest request = new TripCreateRequest(
                "G1001",
                "SHA",
                "NJB",
                DEPART_AT,
                ARRIVE_AT,
                null);

        Set<ConstraintViolation<TripCreateRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("totalQuantity");
    }

    @Test
    void rejectsZeroTotalQuantity() {
        TripCreateRequest request = new TripCreateRequest(
                "G1001",
                "SHA",
                "NJB",
                DEPART_AT,
                ARRIVE_AT,
                0);

        Set<ConstraintViolation<TripCreateRequest>> violations = validator.validate(request);

        assertThat(violations)
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("totalQuantity");
    }
}
