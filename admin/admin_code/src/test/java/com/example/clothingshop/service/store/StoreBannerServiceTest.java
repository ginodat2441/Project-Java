package com.example.clothingshop.service.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.clothingshop.common.BusinessException;
import com.example.clothingshop.model.store.StoreBannerSettings;
import com.example.clothingshop.repository.admin.AdminRepository;
import com.example.clothingshop.repository.store.StoreBannerRepository;
import com.example.clothingshop.service.product.ImageService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

class StoreBannerServiceTest {
  @Test
  void savesIndependentCarouselImagesForEachVisibleSlot() throws Exception {
    List<List<String>> existingSlots =
        List.of(
            List.of("big-1"),
            List.of("small-1"),
            List.of("small-2"),
            List.of(),
            List.of());
    InMemoryBannerRepository repository =
        new InMemoryBannerRepository(settings(existingSlots));
    RecordingAdminRepository admin = new RecordingAdminRepository();
    StoreBannerService service =
        new StoreBannerService(repository, new TestImageService(), admin);

    List<List<MultipartFile>> uploads =
        List.of(
            List.of(image("big-2.png")),
            List.of(image("small-1-2.png")),
            List.of(),
            List.of(),
            List.of());
    StoreBannerSettings result =
        service.update("large-left-2", true, uploads, emptyRemovals(), 7L);

    assertEquals(List.of("big-1", "/uploaded/big-2.png"), result.slotImageUrls().get(0));
    assertEquals(List.of("small-1", "/uploaded/small-1-2.png"), result.slotImageUrls().get(1));
    assertEquals(List.of("small-2"), result.slotImageUrls().get(2));
    assertEquals(result.slotImageUrls(), repository.savedSlots);
    assertEquals(7L, admin.actor);
  }

  @Test
  void rejectsRemovingTheLastImageFromAnEnabledSlot() {
    List<List<String>> existingSlots =
        List.of(List.of("only-image"), List.of(), List.of(), List.of(), List.of());
    InMemoryBannerRepository repository =
        new InMemoryBannerRepository(settings(existingSlots));
    StoreBannerService service = new StoreBannerService(repository, null, null);
    List<List<Integer>> removals =
        Arrays.asList(List.of(1), null, null, null, null);

    assertThrows(
        BusinessException.class,
        () ->
            service.update(
                "single",
                true,
                emptyUploads(),
                removals,
                7L));

    assertNull(repository.savedSlots);
  }

  private static StoreBannerSettings settings(List<List<String>> slots) {
    List<String> firstImages = new ArrayList<>(5);
    for (List<String> slot : slots) firstImages.add(slot.isEmpty() ? null : slot.get(0));
    return new StoreBannerSettings(false, "large-left-2", firstImages, slots);
  }

  private static List<List<MultipartFile>> emptyUploads() {
    return List.of(List.of(), List.of(), List.of(), List.of(), List.of());
  }

  private static List<List<Integer>> emptyRemovals() {
    return Arrays.asList(null, null, null, null, null);
  }

  private static MultipartFile image(String name) {
    return new MockMultipartFile("slotFiles", name, "image/png", new byte[] {1});
  }

  private static final class InMemoryBannerRepository extends StoreBannerRepository {
    private final StoreBannerSettings settings;
    private List<List<String>> savedSlots;

    private InMemoryBannerRepository(StoreBannerSettings settings) {
      super(null);
      this.settings = settings;
    }

    @Override
    public StoreBannerSettings get() {
      return settings;
    }

    @Override
    public void update(boolean enabled, String layout, List<List<String>> slotImageUrls) {
      savedSlots = slotImageUrls;
    }
  }

  private static final class TestImageService extends ImageService {
    private TestImageService() {
      super(null, ".", null, "", "", "");
    }

    @Override
    public String uploadBanner(MultipartFile file) {
      return "/uploaded/" + file.getOriginalFilename();
    }
  }

  private static final class RecordingAdminRepository extends AdminRepository {
    private Long actor;

    private RecordingAdminRepository() {
      super(null);
    }

    @Override
    public void audit(Long actor, String action, String type, Long id) {
      this.actor = actor;
    }
  }
}
