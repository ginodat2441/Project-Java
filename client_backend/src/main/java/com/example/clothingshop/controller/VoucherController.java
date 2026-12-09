package com.example.clothingshop.controller;

import com.example.clothingshop.common.ApiResponse;
import com.example.clothingshop.common.CustomerIdentity;
import com.example.clothingshop.dto.request.VoucherAvailabilityRequest;
import com.example.clothingshop.service.BillService;
import com.example.clothingshop.view.CustomerVoucherView;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vouchers")
public class VoucherController {
    private final BillService service;

    public VoucherController(BillService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<CustomerVoucherView>> available(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) List<Long> productDetailIds) {
        return ApiResponse.ok(
                service.availableVouchers(
                        CustomerIdentity.customerId(jwt), productDetailIds));
    }

    @PostMapping("/checkout")
    public ApiResponse<List<CustomerVoucherView>> availableForCheckout(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody @Valid VoucherAvailabilityRequest request) {
        return ApiResponse.ok(
                service.availableVouchersForCheckout(
                        CustomerIdentity.customerId(jwt), request.items()));
    }
}
