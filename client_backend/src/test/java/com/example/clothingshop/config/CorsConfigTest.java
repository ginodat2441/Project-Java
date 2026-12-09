package com.example.clothingshop.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class CorsConfigTest {
  @Test
  void localFrontendPortsAreAllowedButUnknownOriginsAreRejected() {
    var config =
        new CorsConfig()
            .corsConfigurationSource(
                List.of(
                    "http://localhost:*",
                    "http://127.0.0.1:*",
                    "https://broaden-grating-stoneware.ngrok-free.dev"))
            .getCorsConfiguration(new MockHttpServletRequest("OPTIONS", "/api/auth/login"));

    assertNotNull(config);
    assertEquals("http://localhost:5500", config.checkOrigin("http://localhost:5500"));
    assertEquals("http://127.0.0.1:5500", config.checkOrigin("http://127.0.0.1:5500"));
    assertNull(config.checkOrigin("https://untrusted.example"));
  }
}
