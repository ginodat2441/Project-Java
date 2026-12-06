package com.example.clothingshop.controller.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

class GlobalExceptionHandlerTest {
  @Test
  void unexpectedReadFailureReturnsSafeServerError() {
    HttpServletRequest request =
        new MockHttpServletRequest("GET", "/api/admin/inventory/documents");

    var response =
        new GlobalExceptionHandler()
            .unexpected(new IllegalStateException("internal detail"), request);

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
    assertEquals("Không tải được dữ liệu. Vui lòng thử lại sau.", response.getBody().message());
  }
}
