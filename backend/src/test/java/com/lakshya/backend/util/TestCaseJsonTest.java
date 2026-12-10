package com.lakshya.backend.util;

import static org.junit.jupiter.api.Assertions.*;

import com.lakshya.backend.dto.TestCase;
import java.util.List;
import org.junit.jupiter.api.Test;

class TestCaseJsonTest {
    static final String RAW = """
        {"testCases": [
          {"input": "5\\n2 7 11 15\\n9", "output": "0 1", "hidden": false},
          {"input": "3\\n1 2 3\\n10", "output": "-1 -1", "hidden": true}
        ]}""";

    @Test void parseReturnsAllTestCasesInOrder() {
        List<TestCase> cases = TestCaseJson.parse(RAW);
        assertEquals(2, cases.size());
        assertEquals("0 1", cases.get(0).output());
        assertTrue(cases.get(1).hidden());
    }

    @Test void parseIsNullAndBlankSafe() {
        assertEquals(List.of(), TestCaseJson.parse(null));
        assertEquals(List.of(), TestCaseJson.parse("  "));
        assertEquals(List.of(), TestCaseJson.parse("not json"));
    }

    @Test void stripHiddenRemovesOnlyHiddenCases() {
        List<TestCase> remaining = TestCaseJson.parse(TestCaseJson.stripHidden(RAW));
        assertEquals(1, remaining.size());
        assertFalse(remaining.get(0).hidden());
    }

    @Test void stripHiddenIsNullSafe() {
        assertNull(TestCaseJson.stripHidden(null));
    }

    @Test void stripHiddenFailsClosedOnUnparseableInput() {
        // Unrecognized/unparseable input must come back EMPTY, not unchanged — this is the
        // one function responsible for keeping hidden test cases out of the browser, so a
        // parse failure must fail closed rather than leaking the original (possibly
        // hidden-containing) payload.
        assertEquals("{\"testCases\":[]}", TestCaseJson.stripHidden("not json"));
        assertEquals("{\"testCases\":[]}", TestCaseJson.stripHidden("{}"));
        assertEquals("{\"testCases\":[]}", TestCaseJson.stripHidden("{\"foo\": \"bar\"}"));
    }

    @Test void stripHiddenHandlesBareArrayShape() {
        String bareArray = """
            [
              {"input": "1", "output": "a", "hidden": false},
              {"input": "2", "output": "b", "hidden": true}
            ]""";
        List<TestCase> remaining = TestCaseJson.parse(TestCaseJson.stripHidden(bareArray));
        assertEquals(1, remaining.size());
        assertEquals("a", remaining.get(0).output());
        assertFalse(remaining.get(0).hidden());
    }

    @Test void parseHandlesBareArrayShape() {
        String bareArray = """
            [
              {"input": "1", "output": "a", "hidden": false}
            ]""";
        List<TestCase> cases = TestCaseJson.parse(bareArray);
        assertEquals(1, cases.size());
        assertEquals("a", cases.get(0).output());
    }

    @Test void toJsonRoundTrips() {
        List<TestCase> cases = TestCaseJson.parse(RAW);
        assertEquals(cases, TestCaseJson.parse(TestCaseJson.toJson(cases)));
    }
}
