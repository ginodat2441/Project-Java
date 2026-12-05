function categoryChoices() {
  return lookups.categories.map((c) => {
    const names = [c.NAME],
      seen = new Set([String(c.ID)]);
    let parent = c.PARENT_ID;
    let hidden = Number(c.STATUS) === 0;
    while (parent != null && !seen.has(String(parent))) {
      seen.add(String(parent));
      const p = lookups.categories.find((x) => String(x.ID) === String(parent));
      if (!p) break;
      names.unshift(p.NAME);
      hidden = hidden || Number(p.STATUS) === 0;
      parent = p.PARENT_ID;
    }
    return {
      id: String(c.ID),
      label: names.join(" → ") + (hidden ? " (đã ẩn)" : ""),
    };
  });
}

function categoryPicker(value) {
  const selected = String(value ?? "");
  const choices = categoryChoices();
  return `<label>Danh mục<select name="categoryChoice"><option value="">Không chọn danh mục</option>${choices
    .map(
      (c) =>
        `<option value="${esc(c.id)}" ${c.id === selected ? "selected" : ""}>${esc(c.label)}</option>`,
    )
    .join("")}<option value="__new__">+ Tạo danh mục mới</option></select></label><div class="category-create wide" data-category-create hidden><div><label>Tên danh mục mới<input name="categoryNewName" maxlength="150" autocomplete="off"></label><label>Danh mục cha (không bắt buộc)<select name="categoryNewParent"><option value="">Không có danh mục cha</option>${choices
    .map((c) => `<option value="${esc(c.id)}">${esc(c.label)}</option>`)
    .join("")}</select></label><p class="error" data-category-create-error role="alert"></p><div class="toolbar"><button type="button" data-category-create-save>Tạo và chọn</button><button type="button" class="secondary" data-category-create-cancel>Hủy</button></div></div></div>`;
}

function bindCategoryPicker() {
  const field = $("#editor [name=categoryChoice]");
  const panel = $("#editor [data-category-create]");
  const name = $("#editor [name=categoryNewName]");
  const parent = $("#editor [name=categoryNewParent]");
  const error = $("#editor [data-category-create-error]");
  const save = $("#editor [data-category-create-save]");
  const cancel = $("#editor [data-category-create-cancel]");
  let selectedId = field.value;

  const refreshParents = () => {
    const choices = categoryChoices();
    parent.replaceChildren(new Option("Không có danh mục cha", ""));
    choices.forEach((c) => {
      const option = new Option(c.label, c.id);
      parent.append(option);
    });
  };
  const hide = () => {
    panel.hidden = true;
    field.value = selectedId;
    name.value = "";
    error.textContent = "";
  };

  field.addEventListener("change", () => {
    if (field.value === "__new__") {
      refreshParents();
      error.textContent = "";
      panel.hidden = false;
      name.focus();
      return;
    }
    selectedId = field.value;
    panel.hidden = true;
    name.value = "";
    error.textContent = "";
  });
  cancel.addEventListener("click", hide);
  save.addEventListener("click", async () => {
    if (save.disabled) return;
    const categoryName = name.value.trim();
    if (!categoryName) {
      error.textContent = "Vui lòng nhập tên danh mục.";
      name.focus();
      return;
    }
    save.disabled = true;
    cancel.disabled = true;
    field.disabled = true;
    $("#editor footer button").disabled = true;
    error.textContent = "";
    try {
      const parentId = parent.value ? Number(parent.value) : null;
      const newId = await api("/api/admin/categories", "POST", {
        name: categoryName,
        parentId,
        status: 1,
      });
      lookups.categories.push({ ID: newId, NAME: categoryName, PARENT_ID: parentId, STATUS: 1 });
      const choice = categoryChoices().find((c) => c.id === String(newId));
      const option = new Option(choice.label, choice.id);
      field.insertBefore(option, field.querySelector('option[value="__new__"]'));
      field.value = choice.id;
      selectedId = choice.id;
      refreshParents();
      hide();
    } catch (e) {
      error.textContent = e.message;
    } finally {
      save.disabled = false;
      cancel.disabled = false;
      field.disabled = false;
      $("#editor footer button").disabled = false;
    }
  });
}
