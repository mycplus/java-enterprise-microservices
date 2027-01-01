package com.mycplus.article11.naive;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * Test-only controller for the failure demo. It takes the profile id from the path and never
 * checks who owns that profile.
 */
@RestController
@RequestMapping("/users")
public class NaiveUserDirectoryController {

    public static final UUID CUSTOMER_A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    public static final UUID CUSTOMER_B = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

    private static final Map<UUID, String> EMAILS = Map.of(
            CUSTOMER_A, "customer-a@example.test",
            CUSTOMER_B, "customer-b@example.test");

    @GetMapping("/{id}")
    public Map<String, String> profile(@PathVariable UUID id) {
        return Map.of("id", id.toString(), "email", EMAILS.get(id));
    }
}
