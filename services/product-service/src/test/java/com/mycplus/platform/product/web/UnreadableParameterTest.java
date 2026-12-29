package com.mycplus.platform.product.web;

import com.jayway.jsonpath.JsonPath;
import com.mycplus.platform.product.support.CatalogTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Uses the real server, because MockMvc never decodes a query string. A plain socket sends the request,
 * because Java's HTTP client refuses to build an address with {@code %zz}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(CatalogTestConfiguration.class)
class UnreadableParameterTest {

    @Value("${local.server.port}")
    private int port;

    @Test
    void aBadlyEncodedParameterIsAClientError() throws Exception {
        String response = send("/api/v1/products?search=%zz");

        assertThat(response).startsWith("HTTP/1.1 400").contains("Content-Type: application/problem+json");
        assertThat((String) JsonPath.read(json(response), "$.code")).isEqualTo("INVALID_REQUEST");
        assertThat((String) JsonPath.read(json(response), "$.detail"))
                .isEqualTo("The request parameters could not be read.");
    }

    private String send(String path) throws IOException {
        try (Socket socket = new Socket("127.0.0.1", port)) {
            socket.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String json(String response) {
        return response.substring(response.indexOf('{'), response.lastIndexOf('}') + 1);
    }
}
