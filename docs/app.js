(() => {
  const REPO = "dustinpryor/PeachyStream";
  const FALLBACK = {
    tag: "v1.0.11",
    title: "PeachyStream v1.0.11 (Build 12)",
    apkUrl: `https://github.com/${REPO}/releases/download/v1.0.11/PeachyStream-v1.0.11.apk`,
    releaseUrl: `https://github.com/${REPO}/releases/tag/v1.0.11`,
    sizeLabel: "4.2 MB",
    dateLabel: "Latest release"
  };

  // 1. Interactive preview tab switching
  const tabButtons = document.querySelectorAll("[data-preview-tab]");
  const panels = document.querySelectorAll("[data-preview-panel]");

  tabButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      const target = btn.getAttribute("data-preview-tab");
      tabButtons.forEach((b) => {
        const active = b.getAttribute("data-preview-tab") === target;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-selected", String(active));
      });
      panels.forEach((p) => {
        p.classList.toggle("is-active", p.getAttribute("data-preview-panel") === target);
      });
    });
  });

  // 2. Interactive in-app theme switcher
  const previewShell = document.getElementById("app-preview-shell");
  const swatchButtons = document.querySelectorAll("[data-theme-pick]");

  swatchButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      const theme = btn.getAttribute("data-theme-pick");
      if (previewShell && theme) {
        previewShell.setAttribute("data-theme", theme);
      }
      swatchButtons.forEach((b) => {
        const active = b.getAttribute("data-theme-pick") === theme;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-pressed", String(active));
      });
    });
  });

  // 2b. Copy Downloader code button
  document.querySelectorAll("[data-copy-code]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const code = btn.getAttribute("data-copy-code") || "";
      if (!code) return;
      const onCopied = () => {
        const orig = btn.textContent;
        btn.textContent = "Copied!";
        btn.classList.add("is-copied");
        setTimeout(() => {
          btn.textContent = orig;
          btn.classList.remove("is-copied");
        }, 1800);
      };
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(code).then(onCopied).catch(() => {});
      } else {
        const ta = document.createElement("textarea");
        ta.value = code;
        document.body.appendChild(ta);
        ta.select();
        try {
          document.execCommand("copy");
          onCopied();
        } finally {
          document.body.removeChild(ta);
        }
      }
    });
  });

  // 3. Hydrate latest release info & APK download links live from GitHub Releases API
  function applyRelease(info) {
    document.querySelectorAll("[data-apk-download]").forEach((el) => {
      el.setAttribute("href", info.apkUrl);
    });
    document.querySelectorAll("[data-release-link]").forEach((el) => {
      el.setAttribute("href", info.releaseUrl);
    });
    document.querySelectorAll("[data-version-tag]").forEach((el) => {
      el.textContent = info.tag;
    });
    const heroBtnLabel = document.getElementById("hero-download-label");
    if (heroBtnLabel) {
      heroBtnLabel.textContent = `Download ${info.tag} APK`;
    }
    const releaseTitle = document.getElementById("release-title");
    if (releaseTitle) {
      releaseTitle.textContent = info.title;
    }
    const releaseStats = document.getElementById("release-stats");
    if (releaseStats) {
      releaseStats.textContent = `${info.sizeLabel} • TV Downloader: 3798495 • ${info.dateLabel}`;
    }
    const heroSize = document.getElementById("hero-apk-size");
    if (heroSize) {
      heroSize.textContent = info.sizeLabel;
    }
  }

  applyRelease(FALLBACK);

  fetch(`https://api.github.com/repos/${REPO}/releases/latest`, {
    headers: { Accept: "application/vnd.github+json" }
  })
    .then((res) => (res.ok ? res.json() : null))
    .then((data) => {
      if (!data || !data.tag_name) return;
      const apkAsset = Array.isArray(data.assets)
        ? data.assets.find((a) => typeof a.name === "string" && a.name.endsWith(".apk"))
        : null;
      const sizeMb = apkAsset && apkAsset.size
        ? `${(apkAsset.size / (1024 * 1024)).toFixed(1)} MB`
        : FALLBACK.sizeLabel;
      const pubDate = data.published_at
        ? new Date(data.published_at).toLocaleDateString("en-US", {
            month: "short",
            day: "numeric",
            year: "numeric"
          })
        : FALLBACK.dateLabel;

      applyRelease({
        tag: data.tag_name,
        title: data.name || `PeachyStream ${data.tag_name}`,
        apkUrl: apkAsset ? apkAsset.browser_download_url : data.html_url || FALLBACK.apkUrl,
        releaseUrl: data.html_url || FALLBACK.releaseUrl,
        sizeLabel: sizeMb,
        dateLabel: pubDate
      });
    })
    .catch(() => {
      // Quietly keep static fallback when offline or rate-limited
    });
})();
