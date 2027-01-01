package com.mycplus.platform.user.application;

/**
 * Raised when the authenticated caller has no profile yet. A GET must never create one.
 */
public class ProfileNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ProfileNotFoundException() {
        super("profile was not found");
    }
}
