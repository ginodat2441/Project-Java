/**
* Template Name: eStore
* Template URL: https://bootstrapmade.com/estore-bootstrap-ecommerce-template/
* Updated: Apr 26 2025 with Bootstrap v5.3.5
* Author: BootstrapMade.com
* License: https://bootstrapmade.com/license/
*/

(function() {
  "use strict";

  const toranoStyle = document.createElement("link");
  toranoStyle.rel = "stylesheet";
  toranoStyle.href = "assets/css/torano.css?v=20261203-exclusive-nav-filter-ui-v4";
  document.head.append(toranoStyle);

  function navLink(href, label, className = "torano-nav-menu-link") {
    const link = document.createElement("a");
    link.className = className;
    link.href = href;
    link.textContent = label;
    return link;
  }

  function categoryPath(category, categoriesById) {
    const names = [category.categoryName];
    const seen = new Set([String(category.id)]);
    let parentId = category.parentId;
    while (parentId != null && !seen.has(String(parentId))) {
      const parent = categoriesById.get(String(parentId));
      if (!parent) break;
      seen.add(String(parent.id));
      names.unshift(parent.categoryName);
      parentId = parent.parentId;
    }
    return names.join(" / ");
  }

  function showCatalogMenuError(menu, label, retry) {
    const message = document.createElement("span");
    message.className = "torano-nav-menu-status";
    message.setAttribute("role", "status");
    message.textContent = `Không tải được ${label}.`;
    const retryButton = document.createElement("button");
    retryButton.type = "button";
    retryButton.className = "torano-nav-menu-retry";
    retryButton.textContent = "Thử lại";
    retryButton.addEventListener("click", retry);
    menu.replaceChildren(message, retryButton);
  }

  async function loadCatalogMenu(type) {
    const menu = document.querySelector(`[data-nav-menu="${type}"]`);
    if (!menu) return;
    const label = type === "categories" ? "danh mục" : "thương hiệu";
    try {
      if (!window.ClientStore?.api) throw Error("Client API chưa sẵn sàng.");
      const result =
        type === "categories"
          ? await window.ClientStore.api("/api/products/categories")
          : await window.ClientStore.api("/api/brands?page=1&size=100");
      const entries = type === "categories" ? result : result?.items;
      if (!Array.isArray(entries)) throw Error(`Danh sách ${label} không hợp lệ.`);

      const links = document.createDocumentFragment();
      links.append(navLink(type === "categories" ? "category.html" : "products.html",
        type === "categories" ? "Tất cả danh mục" : "Tất cả sản phẩm",
        "torano-nav-menu-link torano-nav-menu-all"));
      if (type === "categories") {
        const categoriesById = new Map(entries.map((entry) => [String(entry.id), entry]));
        entries.forEach((category) => {
          if (category.id == null || !category.categoryName) return;
          const query = new URLSearchParams({ categoryId: String(category.id) });
          links.append(navLink("products.html?" + query, categoryPath(category, categoriesById)));
        });
      } else {
        entries.forEach((brand) => {
          if (brand.id == null || !brand.brandName) return;
          const query = new URLSearchParams({ brandId: String(brand.id) });
          links.append(navLink("products.html?" + query, brand.brandName));
        });
      }
      if (!entries.length) {
        const message = document.createElement("span");
        message.className = "torano-nav-menu-status";
        message.textContent = `Chưa có ${label} để hiển thị.`;
        links.append(message);
      }
      menu.replaceChildren(links);
    } catch (error) {
      console.error(`Không tải được ${label} cho menu điều hướng.`, error);
      showCatalogMenuError(menu, label, () => loadCatalogMenu(type));
    }
  }

  function setupCatalogNavigation(header) {
    const nav = header.querySelector(".torano-nav");
    if (!nav) return;
    const closeMenus = () =>
      nav.querySelectorAll(".torano-nav-dropdown").forEach((dropdown) => {
        dropdown.classList.remove("is-open");
        dropdown.querySelector("[data-nav-toggle]")?.setAttribute("aria-expanded", "false");
      });
    let clickedDropdown = null;
    nav.addEventListener("pointerover", (event) => {
      if (event.pointerType === "touch") return;
      const dropdown = event.target.closest(".torano-nav-dropdown");
      if (dropdown && dropdown === event.relatedTarget?.closest?.(".torano-nav-dropdown")) return;
      clickedDropdown = null;
      closeMenus();
      if (dropdown) {
        dropdown.classList.add("is-open");
        dropdown.querySelector("[data-nav-toggle]")?.setAttribute("aria-expanded", "true");
      }
    });
    nav.addEventListener("pointerleave", () => {
      clickedDropdown = null;
      closeMenus();
    });
    nav.addEventListener("click", (event) => {
      const toggle = event.target.closest("[data-nav-toggle]");
      if (toggle) {
        const dropdown = toggle.closest(".torano-nav-dropdown");
        const open = clickedDropdown !== dropdown;
        closeMenus();
        dropdown.classList.toggle("is-open", open);
        toggle.setAttribute("aria-expanded", String(open));
        clickedDropdown = open ? dropdown : null;
      } else if (event.target.closest(".torano-nav-menu a")) {
        clickedDropdown = null;
        closeMenus();
      }
    });
    document.addEventListener("click", (event) => {
      if (!nav.contains(event.target)) {
        clickedDropdown = null;
        closeMenus();
      }
    });
    document.addEventListener("keydown", (event) => {
      if (event.key !== "Escape") return;
      const openDropdown = nav.querySelector(".torano-nav-dropdown.is-open");
      if (!openDropdown) return;
      const toggle = openDropdown.querySelector("[data-nav-toggle]");
      clickedDropdown = null;
      closeMenus();
      toggle?.focus();
    });

    const loadMenus = () => {
      loadCatalogMenu("categories");
      loadCatalogMenu("brands");
    };
    if (document.readyState === "loading")
      document.addEventListener("DOMContentLoaded", loadMenus, { once: true });
    else loadMenus();
  }

  function rebuildToranoShell() {
    const file = location.pathname.split("/").pop() || "index.html";
    const oldHeader = document.querySelector("#header");
    const oldFooter = document.querySelector("#footer");
    if (oldHeader) oldHeader.remove();
    if (oldFooter) oldFooter.remove();

    const promo = document.createElement("div");
    promo.className = "torano-promo";
    promo.innerHTML = "<span>Freeship mọi đơn hàng</span><span>Ưu đãi độc quyền</span><span>Đổi hàng trong 30 ngày</span>";
    const header = document.createElement("header");
    header.className = "torano-header";
    header.id = "header";
    header.innerHTML = `
      <div class="torano-header-main">
        <a class="torano-logo" href="index.html">CLOTHING SHOP<small>THỜI TRANG</small></a>
        <form class="torano-search" action="search-results.html" method="get">
          <input type="text" name="q" maxlength="120" placeholder="Bạn đang tìm gì..." aria-label="Tìm kiếm sản phẩm">
          <button type="submit" aria-label="Tìm kiếm">⌕</button>
        </form>
        <div class="torano-actions">
          <a class="client-guest-actions" href="login-register.html">Đăng nhập</a>
          <a href="account.html" class="account-link">Tài khoản</a>
          <a href="cart.html" class="torano-cart"><span class="torano-cart-label">Giỏ hàng</span> <b class="badge">0</b></a>
        </div>
      </div>
      <nav class="torano-nav" aria-label="Menu chính">
        <div class="torano-nav-inner">
          <a href="index.html" data-nav="index.html">Trang chủ</a>
          <a href="products.html" data-nav="products.html">Sản phẩm</a>
          <div class="torano-nav-dropdown">
            <button type="button" class="torano-nav-dropdown-toggle" data-nav-toggle aria-expanded="false" aria-controls="torano-category-menu">
              Danh mục
            </button>
            <div class="torano-nav-menu" id="torano-category-menu" data-nav-menu="categories" aria-label="Danh mục sản phẩm">
              <span class="torano-nav-menu-status" role="status">Đang tải danh mục…</span>
            </div>
          </div>
          <div class="torano-nav-dropdown">
            <button type="button" class="torano-nav-dropdown-toggle" data-nav-toggle aria-expanded="false" aria-controls="torano-brand-menu">
              Thương hiệu
            </button>
            <div class="torano-nav-menu" id="torano-brand-menu" data-nav-menu="brands" aria-label="Thương hiệu sản phẩm">
              <span class="torano-nav-menu-status" role="status">Đang tải thương hiệu…</span>
            </div>
          </div>
        </div>
      </nav>`;
    document.body.prepend(header);
    document.body.prepend(promo);
    setupCatalogNavigation(header);
    document.querySelectorAll(`.torano-nav [data-nav="${file}"]`).forEach((link) => link.classList.add("active"));

    const main = document.querySelector("main");
    if (main) {
      main.className = "torano-main";
    }

    if (file === "index.html" || file === "") {
      if (main) {
        main.innerHTML = `
          <section class="torano-hero">
            <div class="torano-hero-copy">
              <span>Bộ sưu tập mới</span>
              <h1>Phong cách<br>đích thực</h1>
              <p>Thời trang nam hiện đại, chất liệu thoải mái và form dáng tinh tế cho từng khoảnh khắc.</p>
              <a href="products.html">Khám phá ngay</a>
            </div>
            <div class="torano-hero-art">CLOTHING<br>SHOP</div>
          </section>
          <section id="customer-vouchers" hidden>
            <div class="torano-section">
              <div class="torano-section-head"><h2>Voucher dành cho bạn</h2></div>
              <div class="client-voucher-list" data-voucher-list></div>
            </div>
          </section>
          <section class="torano-section" id="category-cards">
            <div class="torano-section-head"><h2>Danh mục nổi bật</h2><a href="category.html">Xem tất cả</a></div>
            <div class="torano-category-grid" id="torano-categories"></div>
          </section>
          <section class="torano-section" id="product-list">
            <div class="torano-section-head"><h2>Sản phẩm nổi bật</h2><a href="products.html">Xem tất cả</a></div>
            <div class="torano-product-grid">
              ${Array.from({length:8}, (_,i) => `
                <article class="product-card" data-fallback-card="${i}">
                  <div class="product-image"><img alt="Sản phẩm" hidden></div>
                  <div class="product-info"><h5><a href="products.html">Sản phẩm đang cập nhật</a></h5><p class="price">Đang cập nhật</p></div>
                </article>`).join("")}
            </div>
          </section>`;
      }
      const categoryHost = document.querySelector("#torano-categories");
      if (categoryHost) {
        fetch("/api/products/categories")
          .then((r) => r.ok ? r.json() : Promise.reject())
          .then((body) => {
            const data = body?.data || body || [];
            categoryHost.innerHTML = (data.length ? data.slice(0, 10) : [
              {id:"", categoryName:"Áo nam"}, {id:"", categoryName:"Quần nam"},
              {id:"", categoryName:"Áo khoác"}, {id:"", categoryName:"Phụ kiện"},
              {id:"", categoryName:"Bộ sưu tập"}
            ]).map((c) => `<a href="${c.id ? "category.html?categoryId="+encodeURIComponent(c.id) : "products.html"}">${c.categoryName}</a>`).join("");
          })
          .catch(() => {
            categoryHost.innerHTML = ["Áo nam","Quần nam","Áo khoác","Phụ kiện","Bộ sưu tập"].map((name) => `<a href="products.html">${name}</a>`).join("");
          });
      }
    }

    if (["products.html","category.html","search-results.html"].includes(file) && main) {
      const title = file === "search-results.html" ? "Tìm kiếm" : file === "category.html" ? "Danh mục" : "Sản phẩm";
      main.innerHTML = `
        <div class="torano-listing">
          <div class="torano-listing-head">
            <h1 id="torano-page-title">${title}</h1>
            <nav aria-label="Đường dẫn"><a href="index.html">Trang chủ</a> / <span class="current">${title}</span></nav>
          </div>
          <div class="torano-listing-layout">
            <aside class="torano-catalog-sidebar" id="category-header">
              <h3>Bộ lọc</h3>
            </aside>
            <section id="category-product-list">
              <div class="container">
                <div class="row client-product-host">
                  ${Array.from({length:15}, (_,i) => `
                    <article class="product-box" data-template-card="${i}">
                      <div class="product-thumb"><img alt="Sản phẩm" hidden></div>
                      <div class="product-content"><h3 class="product-title"><a href="products.html">Sản phẩm đang cập nhật</a></h3><div class="product-price">Đang cập nhật</div></div>
                    </article>`).join("")}
                </div>
              </div>
            </section>
          </div>
          <section id="category-pagination"></section>
        </div>`;
    }

    if (file === "checkout.html" && main) {
      main.innerHTML = `
        <div class="torano-listing torano-checkout">
          <div class="torano-listing-head">
            <h1>Thanh toán</h1>
            <nav aria-label="Đường dẫn"><a href="index.html">Trang chủ</a> / <span>Thanh toán</span></nav>
          </div>
          <div id="checkout" class="torano-checkout-layout">
            <section class="torano-checkout-form">
              <h2>Thông tin đặt hàng</h2>
              <form class="checkout-form"></form>
            </section>
            <aside class="torano-checkout-summary">
              <h2>Tóm tắt đơn hàng</h2>
              <div class="order-summary-header"><span class="item-count">0 sản phẩm</span></div>
              <div class="order-summary-content"></div>
            </aside>
          </div>
        </div>`;
      const checkoutStyle = document.createElement("style");
      checkoutStyle.textContent = `
        .torano-checkout-layout{display:grid;grid-template-columns:minmax(0,1.55fr) minmax(280px,.75fr);gap:20px}
        .torano-checkout-form,.torano-checkout-summary{border:1px solid var(--line,#dedfdc);background:#fff;padding:18px}
        .torano-checkout-summary{position:sticky;top:174px;align-self:start;max-height:calc(100vh - 194px);overflow-y:auto}
        .torano-checkout h2{margin:0 0 16px;font-size:18px;text-transform:uppercase}
        @media(max-width:700px){.torano-checkout-layout{grid-template-columns:1fr}.torano-checkout-summary{position:static;max-height:none}}
      `;
      document.head.append(checkoutStyle);
    }

    document.querySelectorAll(".torano-main .page-title").forEach((node) => node.remove());

    const footer = document.createElement("footer");
    footer.className = "torano-footer";
    footer.id = "footer";
    footer.innerHTML = `
      <div class="torano-footer-inner">
        <div><h2>CLOTHING SHOP</h2><p>Thời trang nam hiện đại với phong cách tối giản, lịch lãm và thoải mái.</p></div>
        <div><h3>Mua sắm</h3><a href="products.html">Sản phẩm</a><a href="category.html">Danh mục</a><a href="cart.html">Giỏ hàng</a></div>
        <div><h3>Hỗ trợ</h3><a href="account.html">Tài khoản</a><a href="account.html#orders">Đơn hàng</a><a href="return-policy.html">Đổi trả</a></div>
      </div>
      <div class="torano-footer-bottom">© 2026 Clothing Shop</div>`;
    document.body.append(footer);
  }

  async function applyBannerOverride() {
    const hero = document.querySelector(".torano-main .torano-hero");
    if (!hero) return;
    try {
      if (!window.ClientStore?.api) throw Error("Client API chưa sẵn sàng.");
      const settings = await window.ClientStore.api("/api/storefront/banner");
      if (settings?.enabled !== true) return;
      const bannerSlotLabels = ["Ảnh lớn", "Ảnh nhỏ 1", "Ảnh nhỏ 2", "Ảnh nhỏ 3", "Ảnh nhỏ 4"];
      const layout = settings.layout === "carousel" ? "single" : settings.layout;
      const slotCount = {
        single: 1,
        "large-left-2": 3,
        "large-left-4": 5,
      }[layout];
      let slotImageUrls;
      if (settings.layout === "carousel") {
        const legacyCarouselUrls = Array.isArray(settings.imageUrls)
          ? settings.imageUrls.filter((url) => typeof url === "string" && url.trim())
          : [];
        slotImageUrls = [legacyCarouselUrls, [], [], [], []];
      } else if (Array.isArray(settings.slotImageUrls)) {
        slotImageUrls = settings.slotImageUrls;
      } else {
        slotImageUrls = Array.isArray(settings.imageUrls)
          ? settings.imageUrls.map((url) =>
              typeof url === "string" && url.trim() ? [url] : [],
            )
          : [];
      }
      if (
        !slotCount ||
        !Array.isArray(slotImageUrls) ||
        slotImageUrls.length < slotCount ||
        slotImageUrls
          .slice(0, slotCount)
          .some(
            (urls) =>
              !Array.isArray(urls) ||
              urls.length < 1 ||
              urls.length > 10 ||
              urls.some((url) => typeof url !== "string" || !url.trim()),
          )
      )
        throw Error("Cấu hình ảnh banner không đầy đủ.");

      const replacement = document.createElement("section");
      replacement.className =
        layout === "single"
          ? "torano-hero torano-hero--image"
          : `torano-hero torano-hero--mosaic torano-hero--${layout}`;
      replacement.setAttribute("aria-label", "Banner trang chủ");
      const imageLoads = [];
      const startCarousels = [];
      const createBannerImage = (url, slotIndex, imageIndex) => {
        const image = document.createElement("img");
        image.alt = `Ảnh ${imageIndex + 1} trong ${bannerSlotLabels[slotIndex]}`;
        imageLoads.push(
          new Promise((resolve, reject) => {
            image.addEventListener("load", resolve, { once: true });
            image.addEventListener(
              "error",
              () => reject(Error(`Không tải được ảnh trong vùng ${slotIndex + 1}.`)),
              { once: true },
            );
          }),
        );
        image.src = url;
        return image;
      };
      const createSlotContent = (slotIndex) => {
        const urls = slotImageUrls[slotIndex];
        if (urls.length === 1) return createBannerImage(urls[0], slotIndex, 0);

        const viewport = document.createElement("div");
        viewport.className = "torano-carousel-viewport";
        viewport.dataset.slotIndex = String(slotIndex + 1);
        viewport.setAttribute("aria-roledescription", "carousel");
        viewport.setAttribute("aria-label", `Carousel ${bannerSlotLabels[slotIndex]}`);
        const track = document.createElement("div");
        track.className = "torano-carousel-track";
        track.dataset.activeIndex = "0";
        track.setAttribute("aria-live", "off");
        const slides = [];
        const dots = [];
        let activeIndex = 0;
        let interval = 0;
        const pauseReasons = new Set();
        const reducedMotion =
          window.matchMedia?.("(prefers-reduced-motion: reduce)").matches === true;
        const showSlide = (index) => {
          activeIndex = (index + urls.length) % urls.length;
          track.dataset.activeIndex = String(activeIndex);
          slides.forEach((slide, slideIndex) =>
            slide.setAttribute("aria-hidden", String(slideIndex !== activeIndex)),
          );
          dots.forEach((dot, dotIndex) =>
            dot.setAttribute("aria-pressed", String(dotIndex === activeIndex)),
          );
        };
        const stopCarousel = () => {
          if (interval) window.clearInterval(interval);
          interval = 0;
        };
        const runCarousel = () => {
          if (reducedMotion || document.hidden || pauseReasons.size || interval) return;
          interval = window.setInterval(() => showSlide(activeIndex + 1), 5000);
        };
        const pause = (reason) => {
          pauseReasons.add(reason);
          stopCarousel();
        };
        const resume = (reason) => {
          pauseReasons.delete(reason);
          runCarousel();
        };

        urls.forEach((url, imageIndex) => {
          const slide = document.createElement("div");
          slide.className = "torano-carousel-slide";
          slide.setAttribute("role", "group");
          slide.setAttribute("aria-label", `Ảnh ${imageIndex + 1} trên ${urls.length}`);
          slide.setAttribute("aria-hidden", String(imageIndex !== 0));
          slide.append(createBannerImage(url, slotIndex, imageIndex));
          slides.push(slide);
          track.append(slide);

          const dot = document.createElement("button");
          dot.type = "button";
          dot.className = "torano-carousel-dot";
          dot.setAttribute("aria-label", `Hiển thị ảnh ${imageIndex + 1}`);
          dot.setAttribute("aria-pressed", String(imageIndex === 0));
          dot.addEventListener("click", () => showSlide(imageIndex));
          dots.push(dot);
        });

        const controls = document.createElement("div");
        controls.className = "torano-carousel-controls";
        const arrows = document.createElement("div");
        arrows.className = "torano-carousel-arrows";
        const previous = document.createElement("button");
        previous.type = "button";
        previous.className = "torano-carousel-arrow";
        previous.setAttribute("aria-label", "Ảnh trước");
        previous.textContent = "‹";
        previous.addEventListener("click", () => showSlide(activeIndex - 1));
        const next = document.createElement("button");
        next.type = "button";
        next.className = "torano-carousel-arrow";
        next.setAttribute("aria-label", "Ảnh tiếp theo");
        next.textContent = "›";
        next.addEventListener("click", () => showSlide(activeIndex + 1));
        arrows.append(previous, next);
        const indicators = document.createElement("div");
        indicators.className = "torano-carousel-dots";
        dots.forEach((dot) => indicators.append(dot));
        controls.append(arrows, indicators);
        viewport.append(track, controls);
        viewport.addEventListener("mouseenter", () => pause("pointer"));
        viewport.addEventListener("mouseleave", () => resume("pointer"));
        viewport.addEventListener("focusin", () => pause("focus"));
        viewport.addEventListener("focusout", (event) => {
          if (!viewport.contains(event.relatedTarget)) resume("focus");
        });
        document.addEventListener("visibilitychange", () => {
          if (document.hidden) pause("hidden");
          else resume("hidden");
        });
        startCarousels.push(runCarousel);
        return viewport;
      };

      if (layout === "single") {
        replacement.append(createSlotContent(0));
      } else {
        const mainImage = document.createElement("div");
        mainImage.className = "torano-banner-main";
        mainImage.append(createSlotContent(0));
        const sideImages = document.createElement("div");
        sideImages.className = "torano-banner-cells";
        for (let index = 1; index < slotCount; index++) {
          const cell = document.createElement("div");
          cell.className = "torano-banner-cell";
          cell.append(createSlotContent(index));
          sideImages.append(cell);
        }
        replacement.append(mainImage, sideImages);
      }

      await Promise.all(imageLoads);
      if (hero.isConnected) {
        hero.replaceWith(replacement);
        const fitBannerToViewport = () => {
          if (window.matchMedia("(max-width: 700px)").matches) {
            replacement.style.removeProperty("--torano-banner-available-height");
          } else {
            const top = replacement.getBoundingClientRect().top + window.scrollY;
            const availableHeight = Math.max(0, window.innerHeight - top);
            replacement.style.setProperty(
              "--torano-banner-available-height",
              `${availableHeight}px`,
            );
          }
          replacement.querySelectorAll(".torano-banner-cell").forEach((cell) => {
            const content = cell.firstElementChild;
            if (!content) return;
            const bounds = cell.getBoundingClientRect();
            const size = Math.min(bounds.width, bounds.height);
            content.style.width = `${size}px`;
            content.style.height = `${size}px`;
          });
        };
        fitBannerToViewport();
        window.addEventListener("resize", fitBannerToViewport, { passive: true });
        startCarousels.forEach((start) => start());
      }
    } catch (error) {
      console.error("Không tải được banner thay thế; giữ banner mặc định.", error);
    }
  }

  rebuildToranoShell();
  if (document.readyState === "loading")
    document.addEventListener("DOMContentLoaded", applyBannerOverride, { once: true });
  else applyBannerOverride();

  function keepFilterInSidebar() {
    const sidebar = document.querySelector("#category-header");
    const form = document.querySelector(".client-filters");
    if (sidebar && form && form.parentElement !== sidebar) sidebar.append(form);
  }

  keepFilterInSidebar();
  [0, 100, 300, 1000].forEach((delay) => window.setTimeout(keepFilterInSidebar, delay));
  new MutationObserver(keepFilterInSidebar).observe(document.querySelector("main") || document.body, {
    childList: true,
    subtree: true,
  });

  // Live catalogue uses the same origin as Spring Boot. Original template stays available.
  if (document.body.dataset.clientStore !== 'true') {
  const shopLink = document.createElement('a');
  shopLink.href = '/shop/index.html';
  shopLink.textContent = 'Mua hàng · Sản phẩm thực tế';
  shopLink.className = 'btn btn-outline-primary m-2';
  document.querySelector('header')?.append(shopLink);
  const liveScript = document.createElement('script');
  liveScript.src = '/store/js/store.js';
  liveScript.defer = true;
  document.body.append(liveScript);
  }

  /**
   * Apply .scrolled class to the body as the page is scrolled down
   */
  function toggleScrolled() {
    const selectBody = document.querySelector('body');
    const selectHeader = document.querySelector('#header');
    if (!selectHeader.classList.contains('scroll-up-sticky') && !selectHeader.classList.contains('sticky-top') && !selectHeader.classList.contains('fixed-top')) return;
    window.scrollY > 100 ? selectBody.classList.add('scrolled') : selectBody.classList.remove('scrolled');
  }

  document.addEventListener('scroll', toggleScrolled);
  window.addEventListener('load', toggleScrolled);

  /**
   * Init swiper sliders
   */
  function initSwiper() {
    document.querySelectorAll(".init-swiper").forEach(function(swiperElement) {
      let config = JSON.parse(
        swiperElement.querySelector(".swiper-config").innerHTML.trim()
      );

      if (swiperElement.classList.contains("swiper-tab")) {
        initSwiperWithCustomPagination(swiperElement, config);
      } else {
        new Swiper(swiperElement, config);
      }
    });
  }

  window.addEventListener("load", initSwiper);

  /**
   * Mobile nav toggle
   */
  const mobileNavToggleBtn = document.querySelector('.mobile-nav-toggle');

  function mobileNavToogle() {
    document.querySelector('body').classList.toggle('mobile-nav-active');
    mobileNavToggleBtn.classList.toggle('bi-list');
    mobileNavToggleBtn.classList.toggle('bi-x');
  }
  if (mobileNavToggleBtn) {
    mobileNavToggleBtn.addEventListener('click', mobileNavToogle);
  }

  /**
   * Hide mobile nav on same-page/hash links
   */
  document.querySelectorAll('#navmenu a').forEach(navmenu => {
    navmenu.addEventListener('click', () => {
      if (document.querySelector('.mobile-nav-active')) {
        mobileNavToogle();
      }
    });

  });

  /**
   * Toggle mobile nav dropdowns
   */
  document.querySelectorAll('.navmenu .toggle-dropdown').forEach(navmenu => {
    navmenu.addEventListener('click', function(e) {
      e.preventDefault();
      this.parentNode.classList.toggle('active');
      this.parentNode.nextElementSibling.classList.toggle('dropdown-active');
      e.stopImmediatePropagation();
    });
  });

  /**
   * Preloader
   */
  const preloader = document.querySelector('#preloader');
  if (preloader) {
    window.addEventListener('load', () => {
      preloader.remove();
    });
  }

  /**
   * Scroll top button
   */
  let scrollTop = document.querySelector('.scroll-top');

  function toggleScrollTop() {
    if (scrollTop) {
      window.scrollY > 100 ? scrollTop.classList.add('active') : scrollTop.classList.remove('active');
    }
  }
  scrollTop.addEventListener('click', (e) => {
    e.preventDefault();
    window.scrollTo({
      top: 0,
      behavior: 'smooth'
    });
  });

  window.addEventListener('load', toggleScrollTop);
  document.addEventListener('scroll', toggleScrollTop);

  /**
   * Animation on scroll function and init
   */
  function aosInit() {
    AOS.init({
      duration: 600,
      easing: 'ease-in-out',
      once: true,
      mirror: false
    });
  }
  window.addEventListener('load', aosInit);

  /**
   * Init isotope layout and filters
   */
  document.querySelectorAll('.isotope-layout').forEach(function(isotopeItem) {
    let layout = isotopeItem.getAttribute('data-layout') ?? 'masonry';
    let filter = isotopeItem.getAttribute('data-default-filter') ?? '*';
    let sort = isotopeItem.getAttribute('data-sort') ?? 'original-order';

    let initIsotope;
    imagesLoaded(isotopeItem.querySelector('.isotope-container'), function() {
      initIsotope = new Isotope(isotopeItem.querySelector('.isotope-container'), {
        itemSelector: '.isotope-item',
        layoutMode: layout,
        filter: filter,
        sortBy: sort
      });
    });

    isotopeItem.querySelectorAll('.isotope-filters li').forEach(function(filters) {
      filters.addEventListener('click', function() {
        isotopeItem.querySelector('.isotope-filters .filter-active').classList.remove('filter-active');
        this.classList.add('filter-active');
        initIsotope.arrange({
          filter: this.getAttribute('data-filter')
        });
        if (typeof aosInit === 'function') {
          aosInit();
        }
      }, false);
    });

  });

  /**
   * Ecommerce Cart Functionality
   * Handles quantity changes and item removal
   */

  function ecommerceCartTools() {
    if (document.body.dataset.clientStore === 'true') return;
    // Get all quantity buttons and inputs directly
    const decreaseButtons = document.querySelectorAll('.quantity-btn.decrease');
    const increaseButtons = document.querySelectorAll('.quantity-btn.increase');
    const quantityInputs = document.querySelectorAll('.quantity-input');
    const removeButtons = document.querySelectorAll('.remove-item');

    // Decrease quantity buttons
    decreaseButtons.forEach(btn => {
      btn.addEventListener('click', function() {
        const quantityInput = btn.closest('.quantity-selector').querySelector('.quantity-input');
        let currentValue = parseInt(quantityInput.value);
        if (currentValue > 1) {
          quantityInput.value = currentValue - 1;
        }
      });
    });

    // Increase quantity buttons
    increaseButtons.forEach(btn => {
      btn.addEventListener('click', function() {
        const quantityInput = btn.closest('.quantity-selector').querySelector('.quantity-input');
        let currentValue = parseInt(quantityInput.value);
        if (currentValue < parseInt(quantityInput.getAttribute('max'))) {
          quantityInput.value = currentValue + 1;
        }
      });
    });

    // Manual quantity inputs
    quantityInputs.forEach(input => {
      input.addEventListener('change', function() {
        let currentValue = parseInt(input.value);
        const min = parseInt(input.getAttribute('min'));
        const max = parseInt(input.getAttribute('max'));

        // Validate input
        if (isNaN(currentValue) || currentValue < min) {
          input.value = min;
        } else if (currentValue > max) {
          input.value = max;
        }
      });
    });

    // Remove item buttons
    removeButtons.forEach(btn => {
      btn.addEventListener('click', function() {
        btn.closest('.cart-item').remove();
      });
    });
  }

  ecommerceCartTools();

  /**
   * Product Image Zoom and Thumbnail Functionality
   */

  function productDetailFeatures() {
    // Initialize Drift for image zoom
    function initDriftZoom() {
      // Check if Drift is available
      if (typeof Drift === 'undefined') {
        console.error('Drift library is not loaded');
        return;
      }

      const driftOptions = {
        paneContainer: document.querySelector('.image-zoom-container'),
        inlinePane: window.innerWidth < 768 ? true : false,
        inlineOffsetY: -85,
        containInline: true,
        hoverBoundingBox: false,
        zoomFactor: 3,
        handleTouch: false
      };

      // Initialize Drift on the main product image
      const mainImage = document.getElementById('main-product-image');
      if (mainImage) {
        new Drift(mainImage, driftOptions);
      }
    }

    // Thumbnail click functionality
    function initThumbnailClick() {
      const thumbnails = document.querySelectorAll('.thumbnail-item');
      const mainImage = document.getElementById('main-product-image');

      if (!thumbnails.length || !mainImage) return;

      thumbnails.forEach(thumbnail => {
        thumbnail.addEventListener('click', function() {
          // Get image path from data attribute
          const imageSrc = this.getAttribute('data-image');

          // Update main image src and zoom attribute
          mainImage.src = imageSrc;
          mainImage.setAttribute('data-zoom', imageSrc);

          // Update active state
          thumbnails.forEach(item => item.classList.remove('active'));
          this.classList.add('active');

          // Reinitialize Drift for the new image
          initDriftZoom();
        });
      });
    }

    // Image navigation functionality (prev/next buttons)
    function initImageNavigation() {
      const prevButton = document.querySelector('.image-nav-btn.prev-image');
      const nextButton = document.querySelector('.image-nav-btn.next-image');

      if (!prevButton || !nextButton) return;

      const thumbnails = Array.from(document.querySelectorAll('.thumbnail-item'));
      if (!thumbnails.length) return;

      // Function to navigate to previous or next image
      function navigateImage(direction) {
        // Find the currently active thumbnail
        const activeIndex = thumbnails.findIndex(thumb => thumb.classList.contains('active'));
        if (activeIndex === -1) return;

        let newIndex;
        if (direction === 'prev') {
          // Go to previous image or loop to the last one
          newIndex = activeIndex === 0 ? thumbnails.length - 1 : activeIndex - 1;
        } else {
          // Go to next image or loop to the first one
          newIndex = activeIndex === thumbnails.length - 1 ? 0 : activeIndex + 1;
        }

        // Simulate click on the new thumbnail
        thumbnails[newIndex].click();
      }

      // Add event listeners to navigation buttons
      prevButton.addEventListener('click', () => navigateImage('prev'));
      nextButton.addEventListener('click', () => navigateImage('next'));
    }

    // Initialize all features
    initDriftZoom();
    initThumbnailClick();
    initImageNavigation();
  }

  if (document.body.dataset.clientStore !== 'true') productDetailFeatures();

  /**
   * Price range slider implementation for price filtering.
   */
  function priceRangeWidget() {
    // Get all price range widgets on the page
    const priceRangeWidgets = document.querySelectorAll('.price-range-container');

    priceRangeWidgets.forEach(widget => {
      const minRange = widget.querySelector('.min-range');
      const maxRange = widget.querySelector('.max-range');
      const sliderProgress = widget.querySelector('.slider-progress');
      const minPriceDisplay = widget.querySelector('.current-range .min-price');
      const maxPriceDisplay = widget.querySelector('.current-range .max-price');
      const minPriceInput = widget.querySelector('.min-price-input');
      const maxPriceInput = widget.querySelector('.max-price-input');
      const applyButton = widget.querySelector('.filter-actions .btn-primary');

      if (!minRange || !maxRange || !sliderProgress || !minPriceDisplay || !maxPriceDisplay || !minPriceInput || !maxPriceInput) return;

      // Slider configuration
      const sliderMin = parseInt(minRange.min);
      const sliderMax = parseInt(minRange.max);
      const step = parseInt(minRange.step) || 1;

      // Initialize with default values
      let minValue = parseInt(minRange.value);
      let maxValue = parseInt(maxRange.value);

      // Set initial values
      updateSliderProgress();
      updateDisplays();

      // Min range input event
      minRange.addEventListener('input', function() {
        minValue = parseInt(this.value);

        // Ensure min doesn't exceed max
        if (minValue > maxValue) {
          minValue = maxValue;
          this.value = minValue;
        }

        // Update min price input and display
        minPriceInput.value = minValue;
        updateDisplays();
        updateSliderProgress();
      });

      // Max range input event
      maxRange.addEventListener('input', function() {
        maxValue = parseInt(this.value);

        // Ensure max isn't less than min
        if (maxValue < minValue) {
          maxValue = minValue;
          this.value = maxValue;
        }

        // Update max price input and display
        maxPriceInput.value = maxValue;
        updateDisplays();
        updateSliderProgress();
      });

      // Min price input change
      minPriceInput.addEventListener('change', function() {
        let value = parseInt(this.value) || sliderMin;

        // Ensure value is within range
        value = Math.max(sliderMin, Math.min(sliderMax, value));

        // Ensure min doesn't exceed max
        if (value > maxValue) {
          value = maxValue;
        }

        // Update min value and range input
        minValue = value;
        this.value = value;
        minRange.value = value;
        updateDisplays();
        updateSliderProgress();
      });

      // Max price input change
      maxPriceInput.addEventListener('change', function() {
        let value = parseInt(this.value) || sliderMax;

        // Ensure value is within range
        value = Math.max(sliderMin, Math.min(sliderMax, value));

        // Ensure max isn't less than min
        if (value < minValue) {
          value = minValue;
        }

        // Update max value and range input
        maxValue = value;
        this.value = value;
        maxRange.value = value;
        updateDisplays();
        updateSliderProgress();
      });

      // Apply button click
      if (applyButton) {
        applyButton.addEventListener('click', function() {
          // This would typically trigger a form submission or AJAX request
          console.log(`Applying price filter: $${minValue} - $${maxValue}`);

          // Here you would typically add code to filter products or redirect to a filtered URL
        });
      }

      // Helper function to update the slider progress bar
      function updateSliderProgress() {
        const range = sliderMax - sliderMin;
        const minPercent = ((minValue - sliderMin) / range) * 100;
        const maxPercent = ((maxValue - sliderMin) / range) * 100;

        sliderProgress.style.left = `${minPercent}%`;
        sliderProgress.style.width = `${maxPercent - minPercent}%`;
      }

      // Helper function to update price displays
      function updateDisplays() {
        minPriceDisplay.textContent = `$${minValue}`;
        maxPriceDisplay.textContent = `$${maxValue}`;
      }
    });
  }
  if (document.body.dataset.clientStore !== 'true') priceRangeWidget();

  /**
   * Ecommerce Checkout Section
   * This script handles the functionality of both multi-step and one-page checkout processes
   */

  function initCheckout() {
    if (document.body.dataset.clientStore === 'true') return;
    // Detect checkout type
    const isMultiStepCheckout = document.querySelector('.checkout-steps') !== null;
    const isOnePageCheckout = document.querySelector('.checkout-section') !== null;

    // Initialize common functionality
    initInputMasks();
    initPromoCode();

    // Initialize checkout type specific functionality
    if (isMultiStepCheckout) {
      initMultiStepCheckout();
    }

    if (isOnePageCheckout) {
      initOnePageCheckout();
    }

    // Initialize tooltips (works for both checkout types)
    initTooltips();
  }

  initCheckout();

  // Function to initialize multi-step checkout
  function initMultiStepCheckout() {
    // Get all checkout elements
    const checkoutSteps = document.querySelectorAll('.checkout-steps .step');
    const checkoutForms = document.querySelectorAll('.checkout-form');
    const nextButtons = document.querySelectorAll('.next-step');
    const prevButtons = document.querySelectorAll('.prev-step');
    const editButtons = document.querySelectorAll('.btn-edit');
    const paymentMethods = document.querySelectorAll('.payment-method-header');
    const summaryToggle = document.querySelector('.btn-toggle-summary');
    const orderSummaryContent = document.querySelector('.order-summary-content');

    // Step Navigation
    nextButtons.forEach(button => {
      button.addEventListener('click', function() {
        const nextStep = parseInt(this.getAttribute('data-next'));
        navigateToStep(nextStep);
      });
    });

    prevButtons.forEach(button => {
      button.addEventListener('click', function() {
        const prevStep = parseInt(this.getAttribute('data-prev'));
        navigateToStep(prevStep);
      });
    });

    editButtons.forEach(button => {
      button.addEventListener('click', function() {
        const editStep = parseInt(this.getAttribute('data-edit'));
        navigateToStep(editStep);
      });
    });

    // Payment Method Selection for multi-step checkout
    paymentMethods.forEach(header => {
      header.addEventListener('click', function() {
        // Get the radio input within this header
        const radio = this.querySelector('input[type="radio"]');
        if (radio) {
          radio.checked = true;

          // Update active state for all payment methods
          const allPaymentMethods = document.querySelectorAll('.payment-method');
          allPaymentMethods.forEach(method => {
            method.classList.remove('active');
          });

          // Add active class to the parent payment method
          this.closest('.payment-method').classList.add('active');

          // Show/hide payment method bodies
          const allPaymentBodies = document.querySelectorAll('.payment-method-body');
          allPaymentBodies.forEach(body => {
            body.classList.add('d-none');
          });

          const selectedBody = this.closest('.payment-method').querySelector('.payment-method-body');
          if (selectedBody) {
            selectedBody.classList.remove('d-none');
          }
        }
      });
    });

    // Order Summary Toggle (Mobile)
    if (summaryToggle) {
      summaryToggle.addEventListener('click', function() {
        this.classList.toggle('collapsed');

        if (orderSummaryContent) {
          orderSummaryContent.classList.toggle('d-none');
        }

        // Toggle icon
        const icon = this.querySelector('i');
        if (icon) {
          if (icon.classList.contains('bi-chevron-down')) {
            icon.classList.remove('bi-chevron-down');
            icon.classList.add('bi-chevron-up');
          } else {
            icon.classList.remove('bi-chevron-up');
            icon.classList.add('bi-chevron-down');
          }
        }
      });
    }

    // Form Validation for multi-step checkout
    const forms = document.querySelectorAll('.checkout-form-element');
    forms.forEach(form => {
      form.addEventListener('submit', function(e) {
        e.preventDefault();

        // Basic validation
        const requiredFields = form.querySelectorAll('[required]');
        let isValid = true;

        requiredFields.forEach(field => {
          if (!field.value.trim()) {
            isValid = false;
            field.classList.add('is-invalid');
          } else {
            field.classList.remove('is-invalid');
          }
        });

        // If it's the final form and valid, show success message
        if (isValid && form.closest('.checkout-form[data-form="4"]')) {
          // Hide form fields
          const formFields = form.querySelectorAll('.form-group, .review-sections, .form-check, .d-flex');
          formFields.forEach(field => {
            field.style.display = 'none';
          });

          // Show success message
          const successMessage = form.querySelector('.success-message');
          if (successMessage) {
            successMessage.classList.remove('d-none');

            // Add animation
            successMessage.style.animation = 'fadeInUp 0.5s ease forwards';
          }

          // Simulate redirect after 3 seconds
          setTimeout(() => {
            // In a real application, this would redirect to an order confirmation page
            console.log('Redirecting to order confirmation page...');
          }, 3000);
        }
      });
    });

    // Function to navigate between steps
    function navigateToStep(stepNumber) {
      // Update steps
      checkoutSteps.forEach(step => {
        const stepNum = parseInt(step.getAttribute('data-step'));

        if (stepNum < stepNumber) {
          step.classList.add('completed');
          step.classList.remove('active');
        } else if (stepNum === stepNumber) {
          step.classList.add('active');
          step.classList.remove('completed');
        } else {
          step.classList.remove('active', 'completed');
        }
      });

      // Update step connectors
      const connectors = document.querySelectorAll('.step-connector');
      connectors.forEach((connector, index) => {
        if (index + 1 < stepNumber) {
          connector.classList.add('completed');
          connector.classList.remove('active');
        } else if (index + 1 === stepNumber - 1) {
          connector.classList.add('active');
          connector.classList.remove('completed');
        } else {
          connector.classList.remove('active', 'completed');
        }
      });

      // Show the corresponding form
      checkoutForms.forEach(form => {
        const formNum = parseInt(form.getAttribute('data-form'));

        if (formNum === stepNumber) {
          form.classList.add('active');

          // Scroll to top of form on mobile
          if (window.innerWidth < 768) {
            form.scrollIntoView({
              behavior: 'smooth',
              block: 'start'
            });
          }
        } else {
          form.classList.remove('active');
        }
      });
    }
  }

  // Function to initialize one-page checkout
  function initOnePageCheckout() {
    // Payment Method Selection for one-page checkout
    const paymentOptions = document.querySelectorAll('.payment-option input[type="radio"]');

    paymentOptions.forEach(option => {
      option.addEventListener('change', function() {
        // Update active class on payment options
        document.querySelectorAll('.payment-option').forEach(opt => {
          opt.classList.remove('active');
        });

        this.closest('.payment-option').classList.add('active');

        // Show/hide payment details
        const paymentId = this.id;
        document.querySelectorAll('.payment-details').forEach(details => {
          details.classList.add('d-none');
        });

        document.getElementById(`${paymentId}-details`).classList.remove('d-none');
      });
    });

    // Form Validation for one-page checkout
    const checkoutForm = document.querySelector('.checkout-form');

    if (checkoutForm) {
      checkoutForm.addEventListener('submit', function(e) {
        e.preventDefault();

        // Basic validation
        const requiredFields = checkoutForm.querySelectorAll('[required]');
        let isValid = true;

        requiredFields.forEach(field => {
          if (!field.value.trim()) {
            isValid = false;
            field.classList.add('is-invalid');

            // Scroll to first invalid field
            if (isValid === false) {
              field.scrollIntoView({
                behavior: 'smooth',
                block: 'center'
              });
              field.focus();
              isValid = null; // Set to null so we only scroll to the first invalid field
            }
          } else {
            field.classList.remove('is-invalid');
          }
        });

        // If form is valid, show success message
        if (isValid === true) {
          // Hide form sections except the last one
          const sections = document.querySelectorAll('.checkout-section');
          sections.forEach((section, index) => {
            if (index < sections.length - 1) {
              section.style.display = 'none';
            }
          });

          // Hide terms checkbox and place order button
          const termsCheck = document.querySelector('.terms-check');
          const placeOrderContainer = document.querySelector('.place-order-container');

          if (termsCheck) termsCheck.style.display = 'none';
          if (placeOrderContainer) placeOrderContainer.style.display = 'none';

          // Show success message
          const successMessage = document.querySelector('.success-message');
          if (successMessage) {
            successMessage.classList.remove('d-none');
            successMessage.style.animation = 'fadeInUp 0.5s ease forwards';
          }

          // Scroll to success message
          const orderReview = document.getElementById('order-review');
          if (orderReview) {
            orderReview.scrollIntoView({
              behavior: 'smooth',
              block: 'start'
            });
          }

          // Simulate redirect after 3 seconds
          setTimeout(() => {
            // In a real application, this would redirect to an order confirmation page
            console.log('Redirecting to order confirmation page...');
          }, 3000);
        }
      });

      // Add input event listeners to clear validation styling when user types
      const formInputs = checkoutForm.querySelectorAll('input, select, textarea');
      formInputs.forEach(input => {
        input.addEventListener('input', function() {
          if (this.value.trim()) {
            this.classList.remove('is-invalid');
          }
        });
      });
    }
  }

  // Function to initialize input masks (common for both checkout types)
  function initInputMasks() {
    // Card number input mask (format: XXXX XXXX XXXX XXXX)
    const cardNumberInput = document.getElementById('card-number');
    if (cardNumberInput) {
      cardNumberInput.addEventListener('input', function(e) {
        let value = e.target.value.replace(/\D/g, '');
        if (value.length > 16) value = value.slice(0, 16);

        // Add spaces after every 4 digits
        let formattedValue = '';
        for (let i = 0; i < value.length; i++) {
          if (i > 0 && i % 4 === 0) {
            formattedValue += ' ';
          }
          formattedValue += value[i];
        }

        e.target.value = formattedValue;
      });
    }

    // Expiry date input mask (format: MM/YY)
    const expiryInput = document.getElementById('expiry');
    if (expiryInput) {
      expiryInput.addEventListener('input', function(e) {
        let value = e.target.value.replace(/\D/g, '');
        if (value.length > 4) value = value.slice(0, 4);

        // Format as MM/YY
        if (value.length > 2) {
          value = value.slice(0, 2) + '/' + value.slice(2);
        }

        e.target.value = value;
      });
    }

    // CVV input mask (3-4 digits)
    const cvvInput = document.getElementById('cvv');
    if (cvvInput) {
      cvvInput.addEventListener('input', function(e) {
        let value = e.target.value.replace(/\D/g, '');
        if (value.length > 4) value = value.slice(0, 4);
        e.target.value = value;
      });
    }

    // Phone number input mask
    const phoneInput = document.getElementById('phone');
    if (phoneInput) {
      phoneInput.addEventListener('input', function(e) {
        let value = e.target.value.replace(/\D/g, '');
        if (value.length > 10) value = value.slice(0, 10);

        // Format as (XXX) XXX-XXXX
        if (value.length > 0) {
          if (value.length <= 3) {
            value = '(' + value;
          } else if (value.length <= 6) {
            value = '(' + value.slice(0, 3) + ') ' + value.slice(3);
          } else {
            value = '(' + value.slice(0, 3) + ') ' + value.slice(3, 6) + '-' + value.slice(6);
          }
        }

        e.target.value = value;
      });
    }

    // ZIP code input mask (5 digits)
    const zipInput = document.getElementById('zip');
    if (zipInput) {
      zipInput.addEventListener('input', function(e) {
        let value = e.target.value.replace(/\D/g, '');
        if (value.length > 5) value = value.slice(0, 5);
        e.target.value = value;
      });
    }
  }

  // Function to handle promo code application (common for both checkout types)
  function initPromoCode() {
    const promoInput = document.querySelector('.promo-code input');
    const promoButton = document.querySelector('.promo-code button');

    if (promoInput && promoButton) {
      promoButton.addEventListener('click', function() {
        const promoCode = promoInput.value.trim();

        if (promoCode) {
          // Simulate promo code validation
          // In a real application, this would make an API call to validate the code

          // For demo purposes, let's assume "DISCOUNT20" is a valid code
          if (promoCode.toUpperCase() === 'DISCOUNT20') {
            // Show success state
            promoInput.classList.add('is-valid');
            promoInput.classList.remove('is-invalid');
            promoButton.textContent = 'Applied';
            promoButton.disabled = true;

            // Update order total (in a real app, this would recalculate based on the discount)
            const orderTotal = document.querySelector('.order-total span:last-child');
            const btnPrice = document.querySelector('.btn-price');

            if (orderTotal) {
              // Apply a 20% discount
              const currentTotal = parseFloat(orderTotal.textContent.replace('$', ''));
              const discountedTotal = (currentTotal * 0.8).toFixed(2);
              orderTotal.textContent = '$' + discountedTotal;

              // Update button price if it exists
              if (btnPrice) {
                btnPrice.textContent = '$' + discountedTotal;
              }

              // Add discount line
              const orderTotals = document.querySelector('.order-totals');
              if (orderTotals) {
                const discountElement = document.createElement('div');
                discountElement.className = 'order-discount d-flex justify-content-between';
                discountElement.innerHTML = `
                <span>Discount (20%)</span>
                <span>-$${(currentTotal * 0.2).toFixed(2)}</span>
              `;

                // Insert before the total
                const totalElement = document.querySelector('.order-total');
                if (totalElement) {
                  orderTotals.insertBefore(discountElement, totalElement);
                }
              }
            }
          } else {
            // Show error state
            promoInput.classList.add('is-invalid');
            promoInput.classList.remove('is-valid');

            // Reset after 3 seconds
            setTimeout(() => {
              promoInput.classList.remove('is-invalid');
            }, 3000);
          }
        }
      });
    }
  }

  // Function to initialize Bootstrap tooltips
  function initTooltips() {
    // Check if Bootstrap's tooltip function exists
    if (typeof bootstrap !== 'undefined' && typeof bootstrap.Tooltip !== 'undefined') {
      const tooltipTriggerList = document.querySelectorAll('[data-bs-toggle="tooltip"]');
      const tooltipList = [...tooltipTriggerList].map(tooltipTriggerEl => new bootstrap.Tooltip(tooltipTriggerEl));
    } else {
      // Fallback for when Bootstrap JS is not loaded
      const cvvHint = document.querySelector('.cvv-hint');
      if (cvvHint) {
        cvvHint.addEventListener('mouseenter', function() {
          this.setAttribute('data-original-title', this.getAttribute('title'));
          this.setAttribute('title', '');
        });

        cvvHint.addEventListener('mouseleave', function() {
          this.setAttribute('title', this.getAttribute('data-original-title'));
        });
      }
    }
  }

  /**
   * Initiate glightbox
   */
  const glightbox = GLightbox({
    selector: '.glightbox'
  });

  /**
   * Initiate Pure Counter
   */
  new PureCounter();

  /**
   * Frequently Asked Questions Toggle
   */
  document.querySelectorAll('.faq-item h3, .faq-item .faq-toggle').forEach((faqItem) => {
    faqItem.addEventListener('click', () => {
      faqItem.parentNode.classList.toggle('faq-active');
    });
  });

})();

(() => {
  const localized = new WeakSet();

  document.addEventListener("invalid", (event) => {
    const field = event.target;
    if (field.validity.customError) return;

    const labels = [...(field.labels || [])].map((label) => {
      const copy = label.cloneNode(true);
      copy.querySelectorAll("input, select, textarea, button").forEach((control) => control.remove());
      return copy.textContent.trim();
    });
    const name = labels.find(Boolean) || field.getAttribute("aria-label") ||
      field.getAttribute("placeholder") || "Trường này";
    const validity = field.validity;
    let reason = "có giá trị không hợp lệ.";
    if (validity.valueMissing) reason = "là trường bắt buộc.";
    else if (validity.typeMismatch || validity.patternMismatch) reason = "không đúng định dạng.";
    else if (validity.tooShort) reason = "phải có ít nhất " + field.minLength + " ký tự.";
    else if (validity.tooLong) reason = "chỉ được có tối đa " + field.maxLength + " ký tự.";
    else if (validity.rangeUnderflow) reason = "phải từ " + field.min + " trở lên.";
    else if (validity.rangeOverflow) reason = "không được vượt quá " + field.max + ".";
    else if (validity.stepMismatch || validity.badInput) reason = "phải nhập giá trị đúng định dạng.";

    field.setCustomValidity(name + " " + reason);
    localized.add(field);
  }, true);

  function clearLocalizedError(event) {
    const field = event.target;
    if (localized.delete(field)) field.setCustomValidity("");
  }

  document.addEventListener("input", clearLocalizedError);
  document.addEventListener("change", clearLocalizedError);
  document.addEventListener("reset", (event) => {
    for (const field of event.target.elements) {
      if (localized.delete(field)) field.setCustomValidity("");
    }
  });
})();
