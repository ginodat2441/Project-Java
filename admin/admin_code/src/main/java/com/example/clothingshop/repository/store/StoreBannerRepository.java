package com.example.clothingshop.repository.store;

import com.example.clothingshop.model.store.StoreBannerSettings;
import com.example.clothingshop.repository.admin.AdminRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public class StoreBannerRepository {
  private final AdminRepository db;

  public StoreBannerRepository(AdminRepository db) {
    this.db = db;
  }

  public StoreBannerSettings get() {
    Map<String, Object> row =
        db.rows(
                "SELECT ENABLED, LAYOUT FROM STORE_BANNER_SETTINGS WHERE ID=1")
            .stream()
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Thiếu cấu hình banner cửa hàng"));
    List<List<String>> slotImageUrls = emptySlots();
    for (Map<String, Object> image :
        db.rows(
            "SELECT SLOT_INDEX, IMAGE_ORDER, IMAGE_URL FROM STORE_BANNER_SLOT_IMAGES"
                + " WHERE SETTINGS_ID=1 ORDER BY SLOT_INDEX, IMAGE_ORDER")) {
      int slotIndex = Math.toIntExact(AdminRepository.number(image, "SLOT_INDEX")) - 1;
      int imageOrder = Math.toIntExact(AdminRepository.number(image, "IMAGE_ORDER"));
      if (slotIndex < 0 || slotIndex >= slotImageUrls.size())
        throw new IllegalStateException("Chỉ số vùng ảnh banner không hợp lệ");
      List<String> slot = slotImageUrls.get(slotIndex);
      if (imageOrder != slot.size() + 1)
        throw new IllegalStateException("Thứ tự ảnh banner không liên tục");
      slot.add((String) image.get("IMAGE_URL"));
    }
    return new StoreBannerSettings(
        AdminRepository.number(row, "ENABLED") == 1,
        layoutName((String) row.get("LAYOUT")),
        firstImages(slotImageUrls),
        slotImageUrls);
  }

  public void update(boolean enabled, String layout, List<List<String>> slotImageUrls) {
    List<String> imageUrls = firstImages(slotImageUrls);
    int updated =
        db.update(
            "UPDATE STORE_BANNER_SETTINGS SET ENABLED=:enabled, LAYOUT=:layout, IMAGE_URL=:url1,"
                + " IMAGE_URL_2=:url2, IMAGE_URL_3=:url3, IMAGE_URL_4=:url4, IMAGE_URL_5=:url5,"
                + " UPDATED_AT=SYSTIMESTAMP WHERE ID=1",
            "enabled",
            enabled ? 1 : 0,
            "layout",
            layout,
            "url1",
            imageUrls.get(0),
            "url2",
            imageUrls.get(1),
            "url3",
            imageUrls.get(2),
            "url4",
            imageUrls.get(3),
            "url5",
            imageUrls.get(4));
    if (updated != 1) throw new IllegalStateException("Không cập nhật được cấu hình banner cửa hàng");
    db.update("DELETE FROM STORE_BANNER_SLOT_IMAGES WHERE SETTINGS_ID=1");
    for (int slotIndex = 0; slotIndex < slotImageUrls.size(); slotIndex++) {
      List<String> slot = slotImageUrls.get(slotIndex);
      for (int imageIndex = 0; imageIndex < slot.size(); imageIndex++) {
        int inserted =
            db.update(
                "INSERT INTO STORE_BANNER_SLOT_IMAGES"
                    + " (SETTINGS_ID, SLOT_INDEX, IMAGE_ORDER, IMAGE_URL)"
                    + " VALUES (1, :slot, :imageOrder, :imageUrl)",
                "slot",
                slotIndex + 1,
                "imageOrder",
                imageIndex + 1,
                "imageUrl",
                slot.get(imageIndex));
        if (inserted != 1)
          throw new IllegalStateException("Không lưu được ảnh banner cho một vùng");
      }
    }
  }

  private static String layoutName(String value) {
    return switch (value) {
      case "SINGLE" -> "single";
      case "LARGE_LEFT_2" -> "large-left-2";
      case "LARGE_LEFT_4" -> "large-left-4";
      default -> throw new IllegalStateException("Bố cục banner cửa hàng không hợp lệ");
    };
  }

  private static List<List<String>> emptySlots() {
    List<List<String>> slots = new ArrayList<>(5);
    for (int i = 0; i < 5; i++) slots.add(new ArrayList<>());
    return slots;
  }

  private static List<String> firstImages(List<List<String>> slotImageUrls) {
    List<String> imageUrls = new ArrayList<>(5);
    for (List<String> slot : slotImageUrls)
      imageUrls.add(slot.isEmpty() ? null : slot.get(0));
    while (imageUrls.size() < 5) imageUrls.add(null);
    return imageUrls;
  }
}
