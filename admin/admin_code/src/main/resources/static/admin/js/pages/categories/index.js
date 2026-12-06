"use strict";

(() => {
  const { params, known, isAdmin, kind, labels, dates, allRows, csv, valuation } =
    window.AdminV8Utils;
  let activeTab = "categories";
  const tabs = () =>
    `<div class="toolbar" role="tablist" aria-label="Quản lý danh mục và thương hiệu">${button(
      "Danh mục",
      "show-categories",
      "",
      `role="tab" aria-selected="${activeTab === "categories"}"${activeTab === "categories" ? "" : ' class="secondary"'}`,
    )}${button(
      "Thương hiệu",
      "show-brands",
      "",
      `role="tab" aria-selected="${activeTab === "brands"}"${activeTab === "brands" ? "" : ' class="secondary"'}`,
    )}</div>`;
  const categories = {
    async render() {
      if (activeTab === "brands") return tabs() + (await window.AdminPages.brands.render());
      const rows = await api("/api/admin/categories?" + params({}));
      lookups = await api("/api/admin/lookups");
      return (
        tabs() +
        searchToolbar("", "Danh mục") +
        `<p class="report-note">Ẩn cha sẽ ẩn hiệu lực toàn nhánh trên cửa hàng và khi đặt đơn. Khôi phục cha giữ nguyên trạng thái riêng của các danh mục con.</p>` +
        table(
          rows,
          [
            [
              "CATEGORY_PATH",
              "Cây danh mục",
              (_, r) =>
                `${"　".repeat(Math.max(0, Number(r.DEPTH || 1) - 1))}${esc(r.CATEGORY_NAME)}`,
            ],
            ["STATUS", "Trạng thái riêng", active],
            ["EFFECTIVE_STATUS", "Hiệu lực cửa hàng", active],
          ],
          (r) => button("Sửa / Ẩn / Khôi phục", "edit", r.ID),
        )
      );
    },
    async action(action, id) {
      if (action === "show-categories" || action === "show-brands") {
        activeTab = action === "show-brands" ? "brands" : "categories";
        page = 1;
        filter = {};
        await load();
        return true;
      }
      if (
        activeTab === "brands" &&
        ["create", "edit", "hide"].includes(action)
      )
        return window.AdminPages.brands.action(action, id);
      return false;
    },
  };
  window.AdminV8.categories = categories;
})();
