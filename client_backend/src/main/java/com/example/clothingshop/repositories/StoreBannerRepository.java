package com.example.clothingshop.repositories;

import com.example.clothingshop.common.SqlHelper;
import com.example.clothingshop.view.StoreBannerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public class StoreBannerRepository {
    private final SqlHelper sql;

    public StoreBannerRepository(SqlHelper sql) {
        this.sql = sql;
    }

    public StoreBannerView find() {
        Map<String, Object> row = sql.maps(
                "SELECT ENABLED, LAYOUT FROM STORE_BANNER_SETTINGS WHERE ID=1",
                Map.of()).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Store banner settings are missing"));
        Object enabled = row.get("ENABLED");
        if (!(enabled instanceof Number status))
            throw new IllegalStateException("Store banner enabled flag is invalid");
        String layout = switch ((String) row.get("LAYOUT")) {
            case "SINGLE" -> "single";
            case "LARGE_LEFT_2" -> "large-left-2";
            case "LARGE_LEFT_4" -> "large-left-4";
            default -> throw new IllegalStateException("Store banner layout is invalid");
        };
        List<List<String>> slotImageUrls = new ArrayList<>(5);
        for (int index = 0; index < 5; index++) slotImageUrls.add(new ArrayList<>());
        for (Map<String, Object> image : sql.maps(
                "SELECT SLOT_INDEX, IMAGE_ORDER, IMAGE_URL FROM STORE_BANNER_SLOT_IMAGES"
                        + " WHERE SETTINGS_ID=1 ORDER BY SLOT_INDEX, IMAGE_ORDER",
                Map.of())) {
            int slotIndex = Math.toIntExact(((Number) image.get("SLOT_INDEX")).longValue()) - 1;
            int imageOrder = Math.toIntExact(((Number) image.get("IMAGE_ORDER")).longValue());
            if (slotIndex < 0 || slotIndex >= slotImageUrls.size())
                throw new IllegalStateException("Store banner slot index is invalid");
            List<String> slot = slotImageUrls.get(slotIndex);
            if (imageOrder != slot.size() + 1)
                throw new IllegalStateException("Store banner image order is invalid");
            slot.add((String) image.get("IMAGE_URL"));
        }
        List<String> imageUrls = slotImageUrls.stream()
                .map(slot -> slot.isEmpty() ? null : slot.get(0))
                .toList();
        return new StoreBannerView(
                status.intValue() == 1,
                layout,
                imageUrls,
                slotImageUrls);
    }
}
