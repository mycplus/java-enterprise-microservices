package com.mycplus.article06.support;

import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only routes that fail in ways the production API does not expose. They live outside the
 * application's scanned package and are imported only by the tests that need them.
 */
@RestController
public class ExplodingController {

    @GetMapping("/api/v1/test/explode")
    public String explode() {
        throw new IllegalStateException(
                "synthetic failure jdbc:mysql://db.internal password=not-a-real-secret");
    }

    @GetMapping("/api/v1/test/method-validation")
    public String methodValidation(@RequestParam @Min(1) int count) {
        return "count=" + count;
    }

    @GetMapping("/api/v1/test/required-parameter")
    public String requiredParameter(@RequestParam String q) {
        return q;
    }
}
