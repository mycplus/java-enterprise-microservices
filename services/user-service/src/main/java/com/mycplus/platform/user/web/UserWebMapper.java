package com.mycplus.platform.user.web;

import com.mycplus.platform.user.application.AddressInput;
import com.mycplus.platform.user.application.AddressView;
import com.mycplus.platform.user.domain.CustomerProfile;

final class UserWebMapper {

    private UserWebMapper() {
    }

    static ProfileResponse toResponse(CustomerProfile profile) {
        return new ProfileResponse(profile.email(), profile.defaultAddressId());
    }

    static AddressResponse toResponse(AddressView view) {
        return new AddressResponse(
                view.address().id(),
                view.address().recipient(),
                view.address().addressLine(),
                view.address().city(),
                view.address().region(),
                view.address().postalCode(),
                view.address().country(),
                view.defaultAddress());
    }

    static AddressInput toInput(AddressRequest request) {
        return new AddressInput(
                request.recipient(),
                request.addressLine(),
                request.city(),
                request.region(),
                request.postalCode(),
                request.country(),
                request.defaultAddress());
    }
}
