package com.example.clothingshop.service.store;

import com.example.clothingshop.common.BusinessException;
import com.example.clothingshop.model.store.StoreBannerSettings;
import com.example.clothingshop.repository.admin.AdminRepository;
import com.example.clothingshop.repository.store.StoreBannerRepository;
import com.example.clothingshop.service.product.ImageService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class StoreBannerService {
  private static final int SLOT_COUNT = 5;
  private static final int MAX_IMAGES_PER_SLOT = 10;
  private static final int MAX_UPLOADS_PER_REQUEST = 10;
  private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;

  private final StoreBannerRepository repository;
  private final ImageService images;
  private final AdminRepository db;

  public StoreBannerService(
      StoreBannerRepository repository, ImageService images, AdminRepository db) {
    this.repository = repository;
    this.images = images;
    this.db = db;
  }

  public StoreBannerSettings get() {
    return repository.get();
  }

  @Transactional
  public StoreBannerSettings update(
      String layout,
      boolean enabled,
      List<List<MultipartFile>> uploadsBySlot,
      List<List<Integer>> removalsBySlot,
      long actor)
      throws IOException {
    String databaseLayout = databaseLayout(layout);
    if (uploadsBySlot == null || uploadsBySlot.size() != SLOT_COUNT)
      throw new BusinessException("Dữ liệu ảnh banner không hợp lệ.");

    List<List<String>> slotImageUrls = copySlots(repository.get().slotImageUrls());
    List<List<MultipartFile>> acceptedUploads = new ArrayList<>(SLOT_COUNT);
    int totalUploads = 0;
    int requiredSlots = requiredSlotCount(layout);

    for (int slotIndex = 0; slotIndex < SLOT_COUNT; slotIndex++) {
      List<String> currentImages = slotImageUrls.get(slotIndex);
      Set<Integer> removedIndexes = removalIndexes(removalsBySlot, slotIndex, currentImages.size());
      List<String> retainedImages = new ArrayList<>();
      for (int imageIndex = 0; imageIndex < currentImages.size(); imageIndex++)
        if (!removedIndexes.contains(imageIndex + 1)) retainedImages.add(currentImages.get(imageIndex));
      slotImageUrls.set(slotIndex, retainedImages);

      List<MultipartFile> slotUploads = new ArrayList<>();
      List<MultipartFile> submitted = uploadsBySlot.get(slotIndex);
      if (submitted != null)
        for (MultipartFile file : submitted) {
          if (file == null || file.isEmpty()) continue;
          if (file.getSize() > MAX_IMAGE_SIZE)
            throw new BusinessException("Mỗi ảnh banner không được vượt quá 5 MB.");
          slotUploads.add(file);
        }

      totalUploads += slotUploads.size();
      if (retainedImages.size() + slotUploads.size() > MAX_IMAGES_PER_SLOT)
        throw new BusinessException("Mỗi vùng banner có thể có tối đa 10 ảnh.");
      acceptedUploads.add(slotUploads);
    }

    if (totalUploads > MAX_UPLOADS_PER_REQUEST)
      throw new BusinessException("Mỗi lần lưu chỉ có thể tải lên tối đa 10 ảnh mới.");
    if (enabled)
      for (int slotIndex = 0; slotIndex < requiredSlots; slotIndex++)
        if (slotImageUrls.get(slotIndex).isEmpty() && acceptedUploads.get(slotIndex).isEmpty())
          throw new BusinessException("Mỗi vùng trong bố cục đang bật cần ít nhất một ảnh.");

    for (int slotIndex = 0; slotIndex < SLOT_COUNT; slotIndex++)
      for (MultipartFile file : acceptedUploads.get(slotIndex))
        slotImageUrls.get(slotIndex).add(images.uploadBanner(file));

    repository.update(enabled, databaseLayout, slotImageUrls);
    db.audit(actor, "UPDATE", "STORE_BANNER_SETTINGS", 1L);
    return new StoreBannerSettings(
        enabled, layout, firstImages(slotImageUrls), slotImageUrls);
  }

  private static List<List<String>> copySlots(List<List<String>> source) {
    if (source == null || source.size() != SLOT_COUNT)
      throw new IllegalStateException("Cấu hình các vùng ảnh banner không hợp lệ");
    List<List<String>> result = new ArrayList<>(SLOT_COUNT);
    for (List<String> slot : source) {
      if (slot == null)
        throw new IllegalStateException("Danh sách ảnh của một vùng banner không hợp lệ");
      result.add(new ArrayList<>(slot));
    }
    return result;
  }

  private static Set<Integer> removalIndexes(
      List<List<Integer>> removalsBySlot, int slotIndex, int imageCount) {
    if (removalsBySlot == null || removalsBySlot.size() != SLOT_COUNT) {
      if (removalsBySlot == null) return Set.of();
      throw new BusinessException("Dữ liệu ảnh cần xóa không hợp lệ.");
    }
    List<Integer> submitted = removalsBySlot.get(slotIndex);
    if (submitted == null || submitted.isEmpty()) return Set.of();
    Set<Integer> indexes = new HashSet<>();
    for (Integer index : submitted)
      if (index == null || index < 1 || index > imageCount || !indexes.add(index))
        throw new BusinessException("Vị trí ảnh cần xóa không hợp lệ.");
    return indexes;
  }

  private static List<String> firstImages(List<List<String>> slotImageUrls) {
    List<String> imageUrls = new ArrayList<>(SLOT_COUNT);
    for (List<String> slot : slotImageUrls)
      imageUrls.add(slot.isEmpty() ? null : slot.get(0));
    return imageUrls;
  }

  private static String databaseLayout(String layout) {
    return switch (layout) {
      case "single" -> "SINGLE";
      case "large-left-2" -> "LARGE_LEFT_2";
      case "large-left-4" -> "LARGE_LEFT_4";
      default -> throw new BusinessException("Bố cục banner không hợp lệ.");
    };
  }

  private static int requiredSlotCount(String layout) {
    return switch (layout) {
      case "single" -> 1;
      case "large-left-2" -> 3;
      case "large-left-4" -> 5;
      default -> throw new BusinessException("Bố cục banner không hợp lệ.");
    };
  }
}
