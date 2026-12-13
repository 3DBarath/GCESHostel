package com.barath.gceshostelserver.service;

import com.barath.common.exception.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class StudentContactNormalizeTest {

    @ParameterizedTest
    @ValueSource(strings = {"9876543210", "98765 43210", "+91 98765-43210", "919876543210", "09876543210", "(98765) 43210"})
    void acceptsTenDigitMobileWithCommonPrefixes(String raw) {
        assertEquals("9876543210", StudentContactService.Companion.normalize(raw));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "12345", "5876543210", "98765432101", "abcdefghij", "+1 9876543210"})
    void refusesAnythingElse(String raw) {
        assertThrows(ValidationException.class, () -> StudentContactService.Companion.normalize(raw));
    }

    @Test
    void refusesNull() {
        assertThrows(ValidationException.class, () -> StudentContactService.Companion.normalize(null));
    }
}
