package com.example.clothingshop.view;

import java.util.List;

public record StoreBannerView(
        boolean enabled,
        String layout,
        List<String> imageUrls,
        List<List<String>> slotImageUrls) {}
