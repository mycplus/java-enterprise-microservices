package com.mycplus.platform.user.web;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.UUID;

public record AddressResponse(
        UUID id,
        String recipient,
        String addressLine,
        String city,
        String region,
        String postalCode,
        String country,
        @JsonProperty("default") boolean defaultAddress) {
}
