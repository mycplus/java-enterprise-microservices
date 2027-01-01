package com.mycplus.platform.user.infrastructure.persistence;

import com.mycplus.platform.user.domain.CustomerAddress;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "customer_address")
public class CustomerAddressEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "customer_profile_id", nullable = false)
    private UUID customerProfileId;

    @Column(name = "recipient", nullable = false, length = 120)
    private String recipient;

    @Column(name = "address_line", nullable = false, length = 200)
    private String addressLine;

    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @Column(name = "region", length = 100)
    private String region;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "country", nullable = false, length = 2)
    private String country;

    protected CustomerAddressEntity() {
    }

    CustomerAddressEntity(CustomerAddress address) {
        this.id = address.id();
        this.customerProfileId = address.customerProfileId();
        updateFrom(address);
    }

    void updateFrom(CustomerAddress address) {
        this.recipient = address.recipient();
        this.addressLine = address.addressLine();
        this.city = address.city();
        this.region = address.region();
        this.postalCode = address.postalCode();
        this.country = address.country();
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerProfileId() {
        return customerProfileId;
    }

    public String getRecipient() {
        return recipient;
    }

    public String getAddressLine() {
        return addressLine;
    }

    public String getCity() {
        return city;
    }

    public String getRegion() {
        return region;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getCountry() {
        return country;
    }

    CustomerAddress toDomain() {
        return new CustomerAddress(id, customerProfileId, recipient, addressLine, city, region, postalCode, country);
    }
}
