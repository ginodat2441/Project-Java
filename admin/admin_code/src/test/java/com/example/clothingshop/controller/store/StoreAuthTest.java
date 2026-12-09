package com.example.clothingshop.controller.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.clothingshop.common.BusinessException;
import com.example.clothingshop.dto.store.StoreRequests;
import com.example.clothingshop.repository.admin.AdminRepository;
import com.example.clothingshop.repository.store.StoreOperationsRepository;
import com.example.clothingshop.service.order.BillService;
import com.example.clothingshop.service.shipping.ShippingQuoteService;
import com.example.clothingshop.service.store.StoreService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;

class StoreAuthTest {
  AdminRepository db;
  PasswordEncoder encoder;
  StoreOperationsRepository queries;
  StoreService store;
  MockHttpSession session;
  MockHttpServletRequest request;

  @BeforeEach
  void setup() {
    db = mock(AdminRepository.class);
    encoder = mock(PasswordEncoder.class);
    queries = mock(StoreOperationsRepository.class);
    store =
        new StoreService(
            db,
            encoder,
            mock(BillService.class),
            mock(ShippingQuoteService.class),
            queries);
    session = new MockHttpSession();
    request = new MockHttpServletRequest();
    request.setSession(session);
  }

  @Test
  void loginTrimsAndLowercasesEmailBeforeLookupAndAcceptsCorrectPassword() {
    when(queries.listUsers(eq("e"), eq("customer@example.com")))
        .thenReturn(List.of(Map.of("ID", 9L, "PASSWORD_HASH", "hash", "AUTH_VERSION", 0L)));
    when(encoder.matches("ValidPassword123!", "hash")).thenReturn(true);

    Object result =
        store.login(
            new StoreRequests.Login("  Customer@Example.com  ", "ValidPassword123!"),
            session,
            request);

    assertEquals(Map.of("success", true), result);
    assertEquals(9L, session.getAttribute("customer"));
  }

  @Test
  void registerRejectsDuplicateEmailWithSpecificMessage() {
    when(queries.findUsersByEmail("e", "customer@example.com"))
        .thenReturn(List.of(Map.of("ID", 9L)));

    BusinessException error =
        assertThrows(
            BusinessException.class,
            () ->
                store.register(
                    new StoreRequests.Register(
                        " Customer@Example.com ",
                        "ValidPassword123!",
                        "Customer",
                        "0900000000"),
                    session,
                    request));

    assertEquals("Email đã được sử dụng", error.getMessage());
  }

  @Test
  void registerNormalizesEmailAndEncodesPassword() {
    when(queries.findUsersByEmail("e", "customer@example.com")).thenReturn(List.of());
    when(queries.findRoles()).thenReturn(Map.of("ID", 3L));
    when(queries.insertUsers(any(Object[].class))).thenReturn(10L);
    when(queries.insertCustomer(any(Object[].class))).thenReturn(9L);
    when(encoder.encode("ValidPassword123!")).thenReturn("encoded-hash");

    store.register(
        new StoreRequests.Register(
            " Customer@Example.com ", "ValidPassword123!", "Customer", "0900000000"),
        session,
        request);

    verify(encoder).encode("ValidPassword123!");
    assertEquals(9L, session.getAttribute("customer"));
  }
}
