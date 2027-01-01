package com.mycplus.platform.user.application;

import com.mycplus.platform.user.domain.CustomerAddress;

public record AddressView(CustomerAddress address, boolean defaultAddress) {
}
