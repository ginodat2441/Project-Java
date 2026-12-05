"use strict";
window.AdminPages ??= {};
window.AdminPages.brands = {
  async render() {
    const query = new URLSearchParams({ page: String(page), size: "10" });
    if (filter.q?.trim()) query.set("keyword", filter.q.trim());
    const response = await api("/api/brands?" + query);
    if (!response?.success || !Array.isArray(response.data?.items))
      throw Error(response?.message || "Không tải được danh sách thương hiệu.");
    const result = response.data;
    return (
      searchToolbar("", "Thương hiệu") +
      table(
        result.items,
        [
          ["id", "ID"],
          ["brandName", "Thương hiệu"],
          ["country", "Quốc gia"],
          [
            "logoUrl",
            "URL logo",
            (url) => {
              const value = String(url || "");
              return value ? esc(value.length > 60 ? value.slice(0, 57) + "…" : value) : "—";
            },
          ],
          ["description", "Mô tả"],
        ],
        (brand) =>
          button("Sửa", "edit", brand.id) +
          button("Ẩn", "hide", brand.id),
      ) +
      pager(result)
    );
  },
  async action(action, id) {
    if (action === "hide") {
      if (
        !confirm(
          "Ẩn thương hiệu này khỏi danh sách lựa chọn? Sản phẩm hiện tại vẫn giữ nguyên thương hiệu.",
        )
      )
        return;
      const response = await api("/api/brands/" + id, "DELETE");
      if (!response?.success) throw Error(response?.message || "Không thể ẩn thương hiệu.");
      notice("Đã ẩn thương hiệu khỏi danh sách lựa chọn.");
      await load();
      return;
    }
    if (action !== "create" && action !== "edit") return false;

    const response = action === "edit" ? await api("/api/brands/" + id) : null;
    if (action === "edit" && !response?.success)
      throw Error(response?.message || "Không thể tải thương hiệu cần sửa.");
    const brand = response?.data || { brandName: "", country: "", logoUrl: "", description: "" };
    if (action === "edit" && !response.data) throw Error("Không tìm thấy thương hiệu cần sửa.");
    modal(
      id ? "Cập nhật thương hiệu" : "Thêm thương hiệu",
      `<div class="grid">
        ${input("brandName", "Tên thương hiệu", brand.brandName, "text", true, 'maxlength="150"')}
        ${input("country", "Quốc gia", brand.country || "", "text", false, 'maxlength="100"')}
        ${input("logoUrl", "URL logo", brand.logoUrl || "", "text", false, 'maxlength="500" placeholder="https://... hoặc /uploads/..."')}
        <label class="wide">Mô tả<textarea name="description" maxlength="1000">${esc(brand.description || "")}</textarea></label>
      </div>`,
      async (data) => {
        const brandName = data.brandName.trim();
        if (!brandName) throw Error("Tên thương hiệu không được để trống.");
        const payload = {
          brandName,
          country: data.country.trim() || null,
          logoUrl: data.logoUrl.trim() || null,
          description: data.description.trim() || null,
        };
        const response = await api(
          "/api/brands" + (id ? "/" + id : ""),
          id ? "PUT" : "POST",
          payload,
        );
        if (!response?.success) throw Error(response?.message || "Không thể lưu thương hiệu.");
      },
    );
  },
};
