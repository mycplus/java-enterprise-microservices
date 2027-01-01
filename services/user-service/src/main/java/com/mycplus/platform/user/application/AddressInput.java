package com.mycplus.platform.user.application;

public record AddressInput(
        String recipient,
        String addressLine,
        String city,
        String region,
        String postalCode,
        String country,
        Boolean defaultAddress) {
}
