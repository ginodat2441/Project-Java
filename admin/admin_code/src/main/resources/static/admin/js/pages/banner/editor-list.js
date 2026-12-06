"use strict";
window.AdminPages ??= {};

const bannerPreviewUrls = new Map();
const bannerRemovals = new Map();
const bannerLayouts = {
  single: { count: 1, label: "Một ảnh ngang toàn khung" },
  "large-left-2": { count: 3, label: "Một ảnh lớn bên trái, hai ảnh nhỏ bên phải" },
  "large-left-4": { count: 5, label: "Một ảnh lớn bên trái, bốn ảnh nhỏ bên phải" },
};
const bannerSlotLabels = ["Ảnh lớn", "Ảnh nhỏ 1", "Ảnh nhỏ 2", "Ảnh nhỏ 3", "Ảnh nhỏ 4"];
const maxImagesPerSlot = 10;
const maxUploadsPerSave = 10;

window.AdminPages.banner = {
  async render() {
    bannerPreviewUrls.forEach((urls) => urls.forEach((url) => URL.revokeObjectURL(url)));
    bannerPreviewUrls.clear();
    bannerRemovals.clear();
    const settings = await api("/api/admin/store/banner");
    const layout = bannerLayouts[settings.layout] ? settings.layout : "single";
    const slots = Array.isArray(settings.slotImageUrls)
      ? settings.slotImageUrls
      : (settings.imageUrls || []).map((url) => (url ? [url] : []));
    return `<section class="card banner-settings">
      <h2>Banner trang chủ</h2>
      <p>Chọn ảnh riêng cho từng vùng. Mỗi vùng có từ hai ảnh trở lên sẽ tự chạy carousel; xóa ảnh không ảnh hưởng các vùng khác.</p>
      <label class="banner-toggle">
        <input id="banner-enabled" type="checkbox" ${settings.enabled ? "checked" : ""}>
        Sử dụng ảnh thay thế
      </label>
      <label class="banner-file-label">Bố cục banner
        <select id="banner-layout">
          ${Object.entries(bannerLayouts)
            .map(
              ([value, option]) =>
                `<option value="${value}" ${layout === value ? "selected" : ""}>${option.label}</option>`,
            )
            .join("")}
        </select>
      </label>
      <p class="muted">Tối đa 10 ảnh mỗi vùng, 10 ảnh mới mỗi lần lưu và 5 MB mỗi ảnh.</p>
      <div id="banner-slot-grid" class="banner-slot-grid" data-layout="${layout}">
        ${bannerSlotLabels
          .map((label, index) => {
            const images = Array.isArray(slots[index]) ? slots[index] : [];
            return `<div class="banner-slot" data-banner-slot-card data-slot-index="${index}" ${index >= bannerLayouts[layout].count ? "hidden" : ""}>
              <label>${label}
                <input type="file" data-banner-files="${index + 1}" accept="image/jpeg,image/png,image/webp" multiple>
              </label>
              <div class="banner-image-list" data-banner-saved-list="${index + 1}">
                ${images
                  .map(
                    (url, imageIndex) => `<figure class="banner-image-item" data-saved-banner-image data-banner-slot-index="${index}" data-image-index="${imageIndex}">
                      <img src="${esc(url)}" alt="${esc(label)} ${imageIndex + 1}">
                      <button type="button" data-remove-banner-image="${index + 1}" data-image-index="${imageIndex}" aria-label="Xóa ảnh ${imageIndex + 1} khỏi ${label}">Xóa</button>
                    </figure>`,
                  )
                  .join("")}
              </div>
              <div class="banner-image-list" data-banner-new-list="${index + 1}"></div>
              <p class="muted" data-banner-empty="${index + 1}" ${images.length ? "hidden" : ""}>Chưa có ảnh</p>
            </div>`;
          })
          .join("")}
      </div>
      <button type="button" class="primary" data-action="save">Lưu cài đặt</button>
    </section>`;
  },

  async action(action) {
    if (action !== "save") return false;
    const enabled = $("#banner-enabled").checked;
    const layout = $("#banner-layout").value;
    const count = bannerLayouts[layout]?.count;
    if (!count) throw Error("Bố cục banner không hợp lệ.");

    const body = new FormData();
    body.append("enabled", String(enabled));
    body.append("layout", layout);
    let totalNewImages = 0;
    for (let index = 1; index <= 5; index++) {
      const files = Array.from($(`[data-banner-files="${index}"]`).files);
      const removals = [...(bannerRemovals.get(index) || [])];
      const savedCount =
        document.querySelectorAll(
          `[data-saved-banner-image][data-banner-slot-index="${index - 1}"]`,
        ).length - removals.length;
      if (files.some((file) => file.size > 5 * 1024 * 1024))
        throw Error("Mỗi ảnh banner không được vượt quá 5 MB.");
      if (savedCount + files.length > maxImagesPerSlot)
        throw Error("Mỗi vùng banner có thể có tối đa 10 ảnh.");
      if (enabled && index <= count && savedCount + files.length < 1)
        throw Error("Mỗi vùng trong bố cục đang bật cần ít nhất một ảnh.");
      totalNewImages += files.length;
      files.forEach((file) => body.append(`slot${index}Files`, file));
      removals.forEach((imageIndex) => body.append(`removeSlot${index}`, String(imageIndex + 1)));
    }
    if (totalNewImages > maxUploadsPerSave)
      throw Error("Mỗi lần lưu chỉ có thể tải lên tối đa 10 ảnh mới.");

    const button = $('[data-action="save"]');
    button.disabled = true;
    try {
      await api("/api/admin/store/banner", "PUT", body);
      notice("Đã lưu cài đặt banner.");
      bannerPreviewUrls.forEach((urls) => urls.forEach((url) => URL.revokeObjectURL(url)));
      bannerPreviewUrls.clear();
      await load();
    } finally {
      if (button.isConnected) button.disabled = false;
    }
  },
};

document.addEventListener("change", (event) => {
  if (event.target.id === "banner-layout") {
    const count = bannerLayouts[event.target.value]?.count || 0;
    $("#banner-slot-grid").dataset.layout = event.target.value;
    document.querySelectorAll("[data-banner-slot-card]").forEach((card) => {
      card.hidden = Number(card.dataset.slotIndex) >= count;
    });
    return;
  }
  const slot = event.target.dataset.bannerFiles;
  if (!slot) return;
  const previousUrls = bannerPreviewUrls.get(slot) || [];
  previousUrls.forEach((url) => URL.revokeObjectURL(url));
  const files = Array.from(event.target.files);
  const previewUrls = files.map((file) => URL.createObjectURL(file));
  bannerPreviewUrls.set(slot, previewUrls);
  const previewList = $(`[data-banner-new-list="${slot}"]`);
  const savedList = $(`[data-banner-saved-list="${slot}"]`);
  const empty = $(`[data-banner-empty="${slot}"]`);
  previewList.replaceChildren();
  files.forEach((file, index) => {
    const figure = document.createElement("figure");
    figure.className = "banner-image-item";
    const image = document.createElement("img");
    image.src = previewUrls[index];
    image.alt = file.name;
    const name = document.createElement("figcaption");
    name.textContent = file.name;
    figure.append(image, name);
    previewList.append(figure);
  });
  empty.hidden =
    files.length > 0 ||
    [...savedList.children].some((image) => !image.hidden);
});

document.addEventListener("click", (event) => {
  const button = event.target.closest("[data-remove-banner-image]");
  if (!button) return;
  const slot = Number(button.dataset.removeBannerImage);
  const imageIndex = Number(button.dataset.imageIndex);
  const removals = bannerRemovals.get(slot) || new Set();
  removals.add(imageIndex);
  bannerRemovals.set(slot, removals);
  button.closest("[data-saved-banner-image]").hidden = true;
  const savedList = $(`[data-banner-saved-list="${slot}"]`);
  const newList = $(`[data-banner-new-list="${slot}"]`);
  $(`[data-banner-empty="${slot}"]`).hidden =
    [...savedList.children].some((image) => !image.hidden) || newList.childElementCount > 0;
});
