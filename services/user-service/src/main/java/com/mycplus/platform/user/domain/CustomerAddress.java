package com.mycplus.platform.user.domain;

import java.util.UUID;

public record CustomerAddress(
        UUID id,
        UUID customerProfileId,
        String recipient,
        String addressLine,
        String city,
        String region,
        String postalCode,
        String country) {
}
