package com.flashticket.common;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.flashticket.auth.AuthenticationFailedException;
import com.flashticket.auth.DuplicateUsernameException;
import com.flashticket.reservation.OutOfStockException;
import com.flashticket.ticket.DuplicateTripException;
import jakarta.validation.ConstraintViolationException;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

class CommonLayerTest {

    @Test
    void apiResponseOkReturnsSuccessEnvelope() {
        ApiResponse<String> response = ApiResponse.ok("payload");

        assertTrue(response.success());
        assertEquals("OK", response.code());
        assertEquals("success", response.message());
        assertEquals("payload", response.data());
    }

    @Test
    void apiResponseFailReturnsErrorEnvelopeWithoutData() {
        ApiResponse<Void> response = ApiResponse.fail(ErrorCode.BAD_REQUEST, "invalid input");

        assertFalse(response.success());
        assertEquals("BAD_REQUEST", response.code());
        assertEquals("invalid input", response.message());
        assertNull(response.data());
    }

    @Test
    void errorCodeContainsExpectedValuesInOrder() {
        String[] names = Arrays.stream(ErrorCode.values())
                .map(Enum::name)
                .toArray(String[]::new);

        assertArrayEquals(new String[] {
                "BAD_REQUEST",
                "UNAUTHORIZED",
                "FORBIDDEN",
                "NOT_FOUND",
                "RATE_LIMITED",
                "OUT_OF_STOCK",
                "DUPLICATE_REQUEST",
                "ORDER_EXPIRED",
                "CONFLICT"
        }, names);
    }

    @Test
    void timeProviderIsSpringComponentAndReturnsCurrentInstant() {
        assertTrue(TimeProvider.class.isAnnotationPresent(Component.class));

        TimeProvider provider = new TimeProvider();
        Instant before = Instant.now();
        Instant value = provider.now();
        Instant after = Instant.now();

        assertNotNull(value);
        assertFalse(value.isBefore(before));
        assertFalse(value.isAfter(after));
    }

    @Test
    void globalExceptionHandlerMapsBadRequestsToApiResponse() throws Exception {
        assertTrue(GlobalExceptionHandler.class.isAnnotationPresent(RestControllerAdvice.class));

        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        Method validation = GlobalExceptionHandler.class.getMethod(
                "handleValidation", MethodArgumentNotValidException.class);
        assertHandler(validation, MethodArgumentNotValidException.class);

        Method illegalArgument = GlobalExceptionHandler.class.getMethod(
                "handleIllegalArgument", IllegalArgumentException.class);
        assertHandler(illegalArgument, IllegalArgumentException.class);

        ApiResponse<Void> response = handler.handleIllegalArgument(new IllegalArgumentException("bad argument"));

        assertFalse(response.success());
        assertEquals("BAD_REQUEST", response.code());
        assertEquals("bad argument", response.message());
        assertNull(response.data());

        Method constraint = GlobalExceptionHandler.class.getMethod(
                "handleConstraint", ConstraintViolationException.class);
        assertHandler(constraint, ConstraintViolationException.class);
        ApiResponse<Void> constraintResponse = handler.handleConstraint(
                new ConstraintViolationException("constraint failed", Set.of()));
        assertEquals("constraint failed", constraintResponse.message());

        Method authFailed = GlobalExceptionHandler.class.getMethod(
                "handleAuthenticationFailed", AuthenticationFailedException.class);
        assertHandler(authFailed, AuthenticationFailedException.class, HttpStatus.UNAUTHORIZED);
        ApiResponse<Void> authResponse = handler.handleAuthenticationFailed(
                new AuthenticationFailedException("invalid username or password"));
        assertEquals("UNAUTHORIZED", authResponse.code());
        assertEquals("invalid username or password", authResponse.message());

        Method duplicateUsername = GlobalExceptionHandler.class.getMethod(
                "handleDuplicateUsername", DuplicateUsernameException.class);
        assertHandler(duplicateUsername, DuplicateUsernameException.class, HttpStatus.CONFLICT);
        ApiResponse<Void> duplicateResponse = handler.handleDuplicateUsername(
                new DuplicateUsernameException("username already exists"));
        assertEquals("CONFLICT", duplicateResponse.code());
        assertEquals("username already exists", duplicateResponse.message());

        Method duplicateTrip = GlobalExceptionHandler.class.getMethod(
                "handleDuplicateTrip", DuplicateTripException.class);
        assertHandler(duplicateTrip, DuplicateTripException.class, HttpStatus.CONFLICT);
        ApiResponse<Void> duplicateTripResponse = handler.handleDuplicateTrip(
                new DuplicateTripException("tripNo already exists"));
        assertEquals("CONFLICT", duplicateTripResponse.code());
        assertEquals("tripNo already exists", duplicateTripResponse.message());

        Method outOfStock = GlobalExceptionHandler.class.getMethod(
                "handleOutOfStock", OutOfStockException.class);
        assertHandler(outOfStock, OutOfStockException.class, HttpStatus.CONFLICT);
        ApiResponse<Void> outOfStockResponse = handler.handleOutOfStock(
                new OutOfStockException("ticket sold out"));
        assertEquals("OUT_OF_STOCK", outOfStockResponse.code());
        assertEquals("ticket sold out", outOfStockResponse.message());
    }

    private static void assertHandler(Method method, Class<?> handledType) {
        assertHandler(method, handledType, HttpStatus.BAD_REQUEST);
    }

    private static void assertHandler(Method method, Class<?> handledType, HttpStatus expectedStatus) {
        ExceptionHandler exceptionHandler = method.getAnnotation(ExceptionHandler.class);
        ResponseStatus responseStatus = method.getAnnotation(ResponseStatus.class);

        assertNotNull(exceptionHandler);
        assertArrayEquals(new Class<?>[] { handledType }, exceptionHandler.value());
        assertNotNull(responseStatus);
        assertEquals(expectedStatus, responseStatus.value());
    }
}
