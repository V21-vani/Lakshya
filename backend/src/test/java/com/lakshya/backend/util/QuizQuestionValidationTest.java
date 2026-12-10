package com.lakshya.backend.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuizQuestionValidationTest {
    @Test void acceptsIndexWithinBounds() {
        assertDoesNotThrow(() -> QuizQuestionValidation.validateCorrectOptionIndex("[\"a\",\"b\",\"c\"]", 2));
    }
    @Test void rejectsIndexAtOrAboveOptionCount() {
        assertThrows(RuntimeException.class,
            () -> QuizQuestionValidation.validateCorrectOptionIndex("[\"a\",\"b\"]", 2));
    }
    @Test void rejectsNegativeIndex() {
        assertThrows(RuntimeException.class,
            () -> QuizQuestionValidation.validateCorrectOptionIndex("[\"a\",\"b\"]", -1));
    }
    @Test void rejectsMalformedOptionsJson() {
        assertThrows(RuntimeException.class,
            () -> QuizQuestionValidation.validateCorrectOptionIndex("not json", 0));
    }
}
