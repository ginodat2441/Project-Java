package com.example.clothingshop.controller;

import com.example.clothingshop.common.ApiResponse;
import com.example.clothingshop.repositories.StoreBannerRepository;
import com.example.clothingshop.view.StoreBannerView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/storefront/banner")
public class StoreBannerController {
    private final StoreBannerRepository repository;

    public StoreBannerController(StoreBannerRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public ApiResponse<StoreBannerView> get() {
        return ApiResponse.ok(repository.find());
    }
}
