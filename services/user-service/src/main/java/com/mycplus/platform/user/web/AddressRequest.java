package com.mycplus.platform.user.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @Schema(example = "Casey Customer")
        @NotBlank
        @Size(max = 120)
        @Pattern(regexp = "^[^\\p{Cntrl}]+$", message = "must not contain control characters")
        String recipient,
        @Schema(example = "1 Market Street")
        @NotBlank
        @Size(max = 200)
        @Pattern(regexp = "^[^\\p{Cntrl}]+$", message = "must not contain control characters")
        String addressLine,
        @Schema(example = "Springfield")
        @NotBlank
        @Size(max = 100)
        @Pattern(regexp = "^[^\\p{Cntrl}]+$", message = "must not contain control characters")
        String city,
        @Schema(example = "IL")
        @Size(max = 100)
        @Pattern(regexp = "^[^\\p{Cntrl}]*$", message = "must not contain control characters")
        String region,
        @Schema(example = "62701")
        @Size(max = 20)
        @Pattern(regexp = "^[^\\p{Cntrl}]*$", message = "must not contain control characters")
        String postalCode,
        @Schema(example = "US")
        @NotBlank
        @Pattern(regexp = "^[A-Z]{2}$", message = "must be two uppercase letters")
        String country,
        @JsonProperty("default")
        Boolean defaultAddress) {
}
