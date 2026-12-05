package com.example.clothingshop.model.store;

import java.util.List;

public record StoreBannerSettings(
    boolean enabled,
    String layout,
    List<String> imageUrls,
    List<List<String>> slotImageUrls) {}
