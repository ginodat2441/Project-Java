package com.example.clothingshop.controller.store;

import com.example.clothingshop.model.store.StoreBannerSettings;
import com.example.clothingshop.service.admin.AdminService;
import com.example.clothingshop.service.store.StoreBannerService;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/store/banner")
public class StoreBannerController {
  private final StoreBannerService service;
  private final AdminService admin;

  public StoreBannerController(StoreBannerService service, AdminService admin) {
    this.service = service;
    this.admin = admin;
  }

  @GetMapping
  public StoreBannerSettings get() {
    return service.get();
  }

  @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public StoreBannerSettings update(
      @RequestParam(name = "layout") String layout,
      @RequestParam(name = "enabled") boolean enabled,
      @RequestParam(name = "slot1Files", required = false) List<MultipartFile> slot1Files,
      @RequestParam(name = "slot2Files", required = false) List<MultipartFile> slot2Files,
      @RequestParam(name = "slot3Files", required = false) List<MultipartFile> slot3Files,
      @RequestParam(name = "slot4Files", required = false) List<MultipartFile> slot4Files,
      @RequestParam(name = "slot5Files", required = false) List<MultipartFile> slot5Files,
      @RequestParam(name = "removeSlot1", required = false) List<Integer> removeSlot1,
      @RequestParam(name = "removeSlot2", required = false) List<Integer> removeSlot2,
      @RequestParam(name = "removeSlot3", required = false) List<Integer> removeSlot3,
      @RequestParam(name = "removeSlot4", required = false) List<Integer> removeSlot4,
      @RequestParam(name = "removeSlot5", required = false) List<Integer> removeSlot5,
      Authentication authentication)
      throws IOException {
    return service.update(
        layout,
        enabled,
        List.of(
            slot1Files == null ? List.of() : slot1Files,
            slot2Files == null ? List.of() : slot2Files,
            slot3Files == null ? List.of() : slot3Files,
            slot4Files == null ? List.of() : slot4Files,
            slot5Files == null ? List.of() : slot5Files),
        Arrays.asList(removeSlot1, removeSlot2, removeSlot3, removeSlot4, removeSlot5),
        admin.actor(authentication.getName()));
  }
}
