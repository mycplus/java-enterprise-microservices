package com.mycplus.platform.user.application;

import java.util.UUID;

/**
 * The only answer for an address that is unknown or belongs to another customer. Do not add an
 * owner field or a different message: the two cases must stay indistinguishable.
 */
public class AddressNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AddressNotFoundException(UUID addressId) {
        super("address " + addressId + " was not found");
    }
}
