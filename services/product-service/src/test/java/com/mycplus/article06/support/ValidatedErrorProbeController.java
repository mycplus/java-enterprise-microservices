package com.mycplus.article06.support;

import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only route using {@code @Validated}, which throws {@code ConstraintViolationException}
 * instead of {@code HandlerMethodValidationException}. Imported only by the error tests.
 */
@RestController
@Validated
public class ValidatedErrorProbeController {

    @GetMapping("/api/v1/test/validated")
    public String validated(@RequestParam @Min(1) int count) {
        return "count=" + count;
    }
}
