(() => {
  const REPO = "dustinpryor/PeachyStream";
  const PERMANENT_APK_URL = `https://github.com/${REPO}/releases/latest/download/PeachyStream-latest.apk`;
  const FALLBACK = {
    tag: "v1.0.21",
    title: "PeachyStream v1.0.21 (Build 22)",
    apkUrl: PERMANENT_APK_URL,
    releaseUrl: `https://github.com/${REPO}/releases/tag/v1.0.21`,
    sizeLabel: "10.0 MB",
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

  // 2. Interactive 14-theme switcher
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

  // 3. Interactive Cinema Player Demo (SkipDB Intro/Credits -> Next Episode, Audio Popover, Start Over, PiP)
  const playerWrap = document.getElementById("player-demo-wrap");
  const audioBtn = document.getElementById("demo-audio-btn");
  const audioPopover = document.getElementById("demo-audio-popover");
  const restartBtn = document.getElementById("demo-restart-btn");
  const pipBtn = document.getElementById("demo-pip-btn");
  const pipExpandBtn = document.getElementById("demo-pip-expand");
  const resumePill = document.getElementById("demo-resume-pill");
  const resumeText = document.getElementById("demo-resume-text");
  const skipPill = document.getElementById("demo-skip-pill");
  const skipLabel = document.getElementById("demo-skip-label");
  const seekFill = document.getElementById("demo-seek-fill");
  const timeCurrent = document.getElementById("demo-time-current");
  const epTitle = document.getElementById("demo-ep-title");
  const epSub = document.getElementById("demo-ep-sub");
  const toastEl = document.getElementById("demo-player-toast");

  let toastTimer = null;
  let activeAudioTrack = "English Dolby Digital+ 5.1";
  let episodeIndex = 0;
  const demoEpisodes = [
    { code: "S02E04", name: "Woe\u2019s Hollow", next: "S02E05" },
    { code: "S02E05", name: "Trojan\u2019s Horse", next: "S02E06" },
    { code: "S02E06", name: "Attila", next: "S02E07" }
  ];

  function showPlayerToast(msg) {
    if (!toastEl) return;
    toastEl.textContent = msg;
    toastEl.classList.add("is-visible");
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove("is-visible"), 2200);
  }

  function refreshEpisodeHud() {
    const ep = demoEpisodes[episodeIndex % demoEpisodes.length];
    if (epTitle) epTitle.textContent = `Severance \u2022 ${ep.code}`;
    if (epSub) epSub.textContent = `${ep.name} \u2022 ${activeAudioTrack}`;
  }

  if (audioBtn && audioPopover) {
    audioBtn.addEventListener("click", () => {
      const open = audioPopover.classList.toggle("is-open");
      audioBtn.classList.toggle("is-active", open);
    });
    document.querySelectorAll("[data-audio-pick]").forEach((trackBtn) => {
      trackBtn.addEventListener("click", () => {
        activeAudioTrack = trackBtn.getAttribute("data-audio-pick") || activeAudioTrack;
        document.querySelectorAll("[data-audio-pick]").forEach((b) => {
          b.classList.toggle("is-selected", b === trackBtn);
        });
        refreshEpisodeHud();
        audioPopover.classList.remove("is-open");
        audioBtn.classList.remove("is-active");
        showPlayerToast(`Audio: ${activeAudioTrack}`);
      });
    });
  }

  function restartDemoPlayback() {
    if (seekFill) seekFill.style.width = "1%";
    if (timeCurrent) timeCurrent.textContent = "00:00";
    if (resumePill) resumePill.style.display = "none";
    if (skipPill && skipLabel) {
      skipPill.setAttribute("data-skip-stage", "intro");
      skipLabel.textContent = "Skip Intro \u2192";
    }
    showPlayerToast("Started over from 00:00");
  }

  if (restartBtn) restartBtn.addEventListener("click", restartDemoPlayback);
  if (resumePill) resumePill.addEventListener("click", restartDemoPlayback);

  if (skipPill && skipLabel) {
    skipPill.addEventListener("click", () => {
      const stage = skipPill.getAttribute("data-skip-stage");
      const ep = demoEpisodes[episodeIndex % demoEpisodes.length];
      if (stage === "intro") {
        if (seekFill) seekFill.style.width = "88%";
        if (timeCurrent) timeCurrent.textContent = "43:40";
        if (resumePill) resumePill.style.display = "none";
        skipPill.setAttribute("data-skip-stage", "credits");
        skipLabel.textContent = `Next: ${ep.next} \u2192`;
        showPlayerToast("Skipped Intro (SkipDB.tv)");
      } else {
        episodeIndex = (episodeIndex + 1) % demoEpisodes.length;
        const nextEp = demoEpisodes[episodeIndex];
        refreshEpisodeHud();
        if (seekFill) seekFill.style.width = "8%";
        if (timeCurrent) timeCurrent.textContent = "00:54";
        if (resumePill && resumeText) {
          resumePill.style.display = "inline-flex";
          resumeText.textContent = "Auto-played next";
        }
        skipPill.setAttribute("data-skip-stage", "intro");
        skipLabel.textContent = "Skip Intro \u2192";
        showPlayerToast(`Up Next: ${nextEp.code} \u2022 ${nextEp.name}`);
      }
    });
  }

  function setPipMode(active) {
    if (!playerWrap) return;
    playerWrap.classList.toggle("is-pip-mode", active);
    if (audioPopover) audioPopover.classList.remove("is-open");
    if (audioBtn) audioBtn.classList.remove("is-active");
  }

  if (pipBtn) pipBtn.addEventListener("click", () => setPipMode(true));
  if (pipExpandBtn) pipExpandBtn.addEventListener("click", () => setPipMode(false));

  // 4. Interactive EPG Sort cycling
  const epgSortBtn = document.getElementById("demo-epg-sort-btn");
  const epgTable = document.getElementById("demo-epg-table");
  const epgSortModes = [
    { label: "Sort: Channel #", compare: (a, b) => Number(a.dataset.epgNum) - Number(b.dataset.epgNum) },
    { label: "Sort: A\u2013Z", compare: (a, b) => (a.dataset.epgName || "").localeCompare(b.dataset.epgName || "") },
    { label: "Sort: Favorites First", compare: (a, b) => Number(b.dataset.epgFav) - Number(a.dataset.epgFav) }
  ];
  let epgSortIdx = 0;

  if (epgSortBtn && epgTable) {
    epgSortBtn.addEventListener("click", () => {
      epgSortIdx = (epgSortIdx + 1) % epgSortModes.length;
      const mode = epgSortModes[epgSortIdx];
      epgSortBtn.textContent = mode.label;
      const rows = Array.from(epgTable.querySelectorAll(".epg-row"));
      rows.sort(mode.compare).forEach((row) => epgTable.appendChild(row));
    });
  }

  // 5. Interactive 5-Day Sports Hub Calendar
  const sportsList = document.getElementById("demo-sports-list");
  const sportsByDay = {
    yest: [
      { league: "NBA \u2022 Final", status: "FINAL", match: "Warriors vs. Suns", score: "118 - 112", channels: ["TNT HD", "NBC Sports Bay Area"] },
      { league: "NHL \u2022 Final", status: "FINAL (OT)", match: "Rangers vs. Bruins", score: "4 - 3", channels: ["ESPN HD", "NESN HD"] }
    ],
    today: [
      { league: "NBA \u2022 Spectrum SportsNet, League Pass", status: "Q3 06:42", match: "Lakers vs. Nuggets", score: "84 - 79", channels: ["Spectrum SportsNet HD", "Altitude Sports", "NBA League Pass 04"] },
      { league: "NFL \u2022 CBS Local", status: "4TH 02:14", match: "Chiefs vs. Bills", score: "27 - 24", channels: ["CBS Local HD", "NFL RedZone"] }
    ],
    tom: [
      { league: "NBA \u2022 ESPN", status: "7:30 PM ET", match: "Celtics vs. Knicks", score: "Upcoming", channels: ["ESPN HD", "MSG Network"] },
      { league: "MLB \u2022 FOX Sports", status: "8:10 PM ET", match: "Dodgers vs. Padres", score: "Upcoming", channels: ["SportsNet LA", "FOX Local HD"] }
    ],
    plus2: [
      { league: "UEFA Champions League \u2022 CBS", status: "3:00 PM ET", match: "Arsenal vs. Real Madrid", score: "Upcoming", channels: ["CBS Sports HD", "TNT Sports 1"] },
      { league: "NHL \u2022 TNT", status: "7:00 PM ET", match: "Avalanche vs. Oilers", score: "Upcoming", channels: ["TNT HD", "Sportsnet West"] }
    ],
    plus3: [
      { league: "UFC Fight Night \u2022 Main Card", status: "10:00 PM ET", match: "Main Event Title Bout", score: "Upcoming", channels: ["ESPN+ PPV 01", "TNT Sports Box Office"] },
      { league: "NBA \u2022 ABC", status: "8:30 PM ET", match: "Bucks vs. Timberwolves", score: "Upcoming", channels: ["ABC Local HD", "FanDuel Sports"] }
    ]
  };

  function renderSportsDay(dayKey) {
    if (!sportsList) return;
    const games = sportsByDay[dayKey] || sportsByDay.today;
    sportsList.innerHTML = games
      .map(
        (g) => `
          <div class="sport-card">
            <div class="sport-head">
              <span>${g.league}</span>
              <span class="sport-live">${g.status}</span>
            </div>
            <div class="sport-match">
              <span>${g.match}</span>
              <span>${g.score}</span>
            </div>
            <div class="sport-channels">
              ${g.channels
                .map((ch, idx) => `<span class="channel-chip${idx > 0 ? " channel-chip--muted" : ""}">${ch}</span>`)
                .join("")}
            </div>
          </div>
        `
      )
      .join("");
  }

  renderSportsDay("today");
  document.querySelectorAll("[data-sport-day]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const day = btn.getAttribute("data-sport-day") || "today";
      document.querySelectorAll("[data-sport-day]").forEach((b) => {
        b.classList.toggle("is-active", b === btn);
      });
      renderSportsDay(day);
    });
  });

  // 6. Interactive VOD Sort cycling
  const vodSortBtn = document.getElementById("demo-vod-sort-btn");
  const vodGrid = document.getElementById("demo-vod-grid");
  const vodSortModes = [
    { label: "Sort: Release Date", compare: (a, b) => Number(b.dataset.vodYear) - Number(a.dataset.vodYear) },
    { label: "Sort: Highest Rated", compare: (a, b) => Number(b.dataset.vodRating) - Number(a.dataset.vodRating) },
    { label: "Sort: A\u2013Z", compare: (a, b) => (a.dataset.vodTitle || "").localeCompare(b.dataset.vodTitle || "") }
  ];
  let vodSortIdx = 0;

  if (vodSortBtn && vodGrid) {
    vodSortBtn.addEventListener("click", () => {
      vodSortIdx = (vodSortIdx + 1) % vodSortModes.length;
      const mode = vodSortModes[vodSortIdx];
      vodSortBtn.textContent = mode.label;
      const tiles = Array.from(vodGrid.querySelectorAll(".vod-tile"));
      tiles.sort(mode.compare).forEach((tile) => vodGrid.appendChild(tile));
    });
  }

  // 7. Interactive Universal Search Demo
  const searchInput = document.getElementById("demo-search-input");
  const searchResults = document.getElementById("demo-search-results");
  const searchCatalog = [
    { title: "Lakers vs. Nuggets (Q3 84-79)", meta: "Spectrum SportsNet HD \u2022 Live Now", type: "SPORTS" },
    { title: "ESPN HD", meta: "On Now: Lakers at Celtics \u2022 Catch-Up 7d", type: "LIVE TV" },
    { title: "Dune: Part Two (2024)", meta: "Resume 1:12:05 \u2022 Dolby Digital+ 5.1", type: "MOVIE" },
    { title: "Severance", meta: "2 Seasons \u2022 Resume S02E04 \u2022 SkipDB Ready", type: "SHOW" },
    { title: "Spectrum SportsNet HD", meta: "Regional Sports \u2022 Auto-English AC-3", type: "LIVE TV" }
  ];

  function renderSearch(query) {
    if (!searchResults) return;
    const q = (query || "").trim().toLowerCase();
    const matches = q
      ? searchCatalog.filter((item) => `${item.title} ${item.meta} ${item.type}`.toLowerCase().includes(q))
      : searchCatalog.slice(0, 4);

    if (!matches.length) {
      searchResults.innerHTML = `<div class="search-result-row"><div><strong>No matching demo items</strong><small>Try "Lakers", "ESPN", "Dune", or "Severance"</small></div><span class="search-type-tag">SEARCH</span></div>`;
      return;
    }

    searchResults.innerHTML = matches
      .slice(0, 4)
      .map(
        (m) => `
          <div class="search-result-row">
            <div>
              <strong>${m.title}</strong>
              <small>${m.meta}</small>
            </div>
            <span class="search-type-tag">${m.type}</span>
          </div>
        `
      )
      .join("");
  }

  renderSearch("");
  if (searchInput) {
    searchInput.addEventListener("input", () => renderSearch(searchInput.value));
  }
  document.querySelectorAll("[data-search-fill]").forEach((chip) => {
    chip.addEventListener("click", () => {
      const val = chip.getAttribute("data-search-fill") || "";
      if (searchInput) searchInput.value = val;
      renderSearch(val);
    });
  });

  // 8. Copy buttons (Downloader Code + Permanent Auto-Latest URL)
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

  // 9. Scroll-reveal micro-animation
  const revealEls = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window && revealEls.length) {
    const io = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-visible");
            io.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12 }
    );
    revealEls.forEach((el) => io.observe(el));
  } else {
    revealEls.forEach((el) => el.classList.add("is-visible"));
  }

  // 10. Hydrate latest release info live from GitHub Releases API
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
      releaseStats.textContent = `${info.sizeLabel} \u2022 TV Downloader: 4119288 \u2022 ${info.dateLabel}`;
    }
    const heroSize = document.getElementById("hero-apk-size");
    if (heroSize) {
      heroSize.textContent = info.sizeLabel;
    }
    const adbCmd = document.getElementById("adb-install-cmd");
    if (adbCmd) {
      adbCmd.textContent = `adb install -r PeachyStream-${info.tag}.apk`;
    }
  }

  applyRelease(FALLBACK);

  fetch(`https://api.github.com/repos/${REPO}/releases/latest`, {
    headers: { Accept: "application/vnd.github+json" }
  })
    .then((res) => (res.ok ? res.json() : null))
    .then((data) => {
      if (!data || !data.tag_name) return;
      const assets = Array.isArray(data.assets) ? data.assets : [];
      const latestFixedAsset = assets.find((a) => a.name === "PeachyStream-latest.apk");
      const versionedApk = assets.find((a) => typeof a.name === "string" && a.name.endsWith(".apk"));
      const apkAsset = latestFixedAsset || versionedApk;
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
        apkUrl: apkAsset ? apkAsset.browser_download_url : PERMANENT_APK_URL,
        releaseUrl: data.html_url || FALLBACK.releaseUrl,
        sizeLabel: sizeMb,
        dateLabel: pubDate
      });
    })
    .catch(() => {
      // Quietly keep static fallback when offline or rate-limited
    });
})();
