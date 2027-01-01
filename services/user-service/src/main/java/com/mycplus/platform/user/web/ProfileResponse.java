package com.mycplus.platform.user.web;

import java.util.UUID;

public record ProfileResponse(String email, UUID defaultAddressId) {
}
