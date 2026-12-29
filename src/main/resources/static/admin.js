const sehemuIngia = document.getElementById("sehemu-ingia");
const sehemuAdmin = document.getElementById("sehemu-admin");
const kosaIngia = document.getElementById("kosa-ingia");

function onyesha(ameingia) {
  sehemuIngia.hidden = ameingia;
  sehemuAdmin.hidden = !ameingia;
}

// Menyu ya pembeni: onyesha paneli moja tu kwa wakati.
document.querySelectorAll(".admin-nav button[data-panel]").forEach(function (kitufe) {
  kitufe.addEventListener("click", function () {
    const panelId = kitufe.dataset.panel;
    document.querySelectorAll(".admin-panel").forEach(function (paneli) {
      paneli.hidden = paneli.id !== panelId;
    });
    document.querySelectorAll(".admin-nav button[data-panel]").forEach(function (item) {
      item.setAttribute("aria-pressed", item === kitufe ? "true" : "false");
    });
    if (panelId === "panel-summary") pakiaMapato();
    if (panelId === "panel-report") pakiaRipoti();
    if (panelId === "panel-package-analytics") pakiaUchambuzi();
  });
});

async function pakiaMapato() {
  const status = document.getElementById("revenue-status");
  status.textContent = "Inapakia mapato…";
  try {
    const jibu = await fetch("/api/admin/revenue");
    if (jibu.status === 401) { onyesha(false); return; }
    if (!jibu.ok) throw new Error("Mapato hayajapatikana");
    const rows = await jibu.json();
    const fedha = new Intl.NumberFormat("en-TZ");
    ["today", "week", "month"].forEach(function (period) {
      const row = rows.find(function (r) { return r.period === period; });
      document.getElementById("revenue-" + period).textContent = "TSh " + fedha.format(row ? row.revenue : 0);
      document.getElementById("payments-" + period).textContent = (row ? row.payments : 0) + " malipo";
    });
    const month = rows.find(function (r) { return r.period === "month"; });
    document.getElementById("revenue-vouchers").textContent = "Vocha zilizotumika mwezi huu: " + (month ? month.voucher_uses : 0) + ". Matumizi ya vocha hayahesabiwi kama mauzo ya fedha.";
    const simulated = document.getElementById("revenue-simulated");
    simulated.hidden = !month || Number(month.simulated) === 0;
    simulated.textContent = "Malipo ya majaribio mwezi huu, hayajajumuishwa kwenye mapato: TSh " + fedha.format(month ? month.simulated : 0);
    status.textContent = "Imesasishwa saa " + new Date().toLocaleTimeString("en-GB", { timeZone: "Africa/Dar_es_Salaam", hour12: false });
  } catch (e) {
    status.textContent = "Imeshindikana kupata mapato. Jaribu kusasisha tena.";
  }
}

document.getElementById("refresh-revenue").addEventListener("click", pakiaMapato);

function leoTanzania() {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Africa/Dar_es_Salaam", year: "numeric", month: "2-digit", day: "2-digit"
  }).formatToParts(new Date());
  const sehemu = Object.fromEntries(parts.map(function (p) { return [p.type, p.value]; }));
  return sehemu.year + "-" + sehemu.month + "-" + sehemu.day;
}

const reportFrom = document.getElementById("report-from");
const reportTo = document.getElementById("report-to");
reportFrom.value = reportTo.value = leoTanzania();

async function pakiaRipoti() {
  const status = document.getElementById("report-status");
  if (!reportFrom.value || !reportTo.value || reportFrom.value > reportTo.value) {
    status.textContent = "Chagua tarehe sahihi za kuanzia na mpaka.";
    return;
  }
  status.textContent = "Inapakia ripoti…";
  try {
    const params = new URLSearchParams({ from: reportFrom.value, to: reportTo.value });
    const jibu = await fetch("/api/admin/payment-report?" + params.toString());
    if (jibu.status === 401) { onyesha(false); return; }
    if (!jibu.ok) throw new Error("Ripoti haijapatikana");
    const data = await jibu.json();
    const t = data.totals;
    document.getElementById("report-amount").textContent = "TSh " + Number(t.amount).toLocaleString("en-TZ");
    ["paid", "pending", "failed", "expired"].forEach(function (key) {
      document.getElementById("report-" + key).textContent = t[key];
    });
    document.getElementById("report-simulated").textContent = "Malipo ya majaribio yaliyofanikiwa: " + t.simulated + ". Hayajajumuishwa kwenye jumla.";
    const hali = { paid: "Imefanikiwa", pending: "Inasubiri", failed: "Imeshindwa", expired: "Muda umeisha" };
    jazaJedwali("report-mwili", data.rows.map(function (r) {
      return [r.id, r.simu, "TSh " + Number(r.bei).toLocaleString("en-TZ"),
        (hali[r.hali] || r.hali) + (r.simulated ? " (jaribio)" : ""), tarehe(r.report_at)];
    }));
    status.textContent = data.rows.length ? "Ripoti imepatikana." : "Hakuna malipo katika kipindi hiki.";
  } catch (e) {
    status.textContent = "Imeshindikana kupata ripoti. Jaribu tena.";
  }
}

document.getElementById("report-form").addEventListener("submit", function (e) {
  e.preventDefault();
  pakiaRipoti();
});

const analyticsFrom = document.getElementById("analytics-from");
const analyticsTo = document.getElementById("analytics-to");
analyticsTo.value = leoTanzania();
analyticsFrom.value = analyticsTo.value.slice(0, 7) + "-01";

async function pakiaUchambuzi() {
  const status = document.getElementById("analytics-status");
  if (!analyticsFrom.value || !analyticsTo.value || analyticsFrom.value > analyticsTo.value) {
    status.textContent = "Chagua tarehe sahihi za kuanzia na mpaka.";
    return;
  }
  status.textContent = "Inapakia uchambuzi…";
  try {
    const params = new URLSearchParams({ from: analyticsFrom.value, to: analyticsTo.value });
    const jibu = await fetch("/api/admin/package-analytics?" + params.toString());
    if (jibu.status === 401) { onyesha(false); return; }
    if (!jibu.ok) throw new Error("Uchambuzi haujapatikana");
    const rows = await jibu.json();
    const matumizi = function (r) { return Number(r.sales) + Number(r.voucher_uses); };
    const highest = Math.max(0, ...rows.map(matumizi));
    document.getElementById("analytics-top").textContent = highest
      ? rows.filter(function (r) { return matumizi(r) === highest; }).map(function (r) { return r.jina; }).join(", ") + " (" + highest + ")"
      : "Hakuna bado";
    const revenue = rows.reduce(function (sum, r) { return sum + Number(r.revenue); }, 0);
    const trials = rows.reduce(function (sum, r) { return sum + Number(r.trials); }, 0);
    document.getElementById("analytics-revenue").textContent = "TSh " + revenue.toLocaleString("en-TZ");
    document.getElementById("analytics-trials").textContent = trials;
    jazaJedwali("analytics-mwili", rows.map(function (r) {
      return [r.jina, r.sales, r.voucher_uses, r.trials, "TSh " + Number(r.revenue).toLocaleString("en-TZ")];
    }));
    status.textContent = "Uchambuzi umesasishwa.";
  } catch (e) {
    status.textContent = "Imeshindikana kupata uchambuzi. Jaribu tena.";
  }
}

document.getElementById("analytics-form").addEventListener("submit", function (e) {
  e.preventDefault();
  pakiaUchambuzi();
});

// Database inahifadhi UTC. Hapa tunaibadilisha kuwa saa za Tanzania.
function tarehe(iso) {
  if (!iso) return "-";
  return new Date(iso).toLocaleString("en-GB", {
    timeZone: "Africa/Dar_es_Salaam",
    hour12: false
  });
}

function mudaLabel(dakika) {
  if (dakika % 1440 === 0) return (dakika / 1440) + " siku";
  if (dakika % 60 === 0) return (dakika / 60) + " saa";
  if (dakika >= 60) return Math.floor(dakika / 60) + " saa " + (dakika % 60) + " dk";
  return dakika + " dk";
}

function jazaJedwali(mwiliId, safu) {
  const mwili = document.getElementById(mwiliId);
  mwili.textContent = "";
  safu.forEach(function (mstari) {
    const tr = document.createElement("tr");
    mstari.forEach(function (v) {
      const td = document.createElement("td");
      td.textContent = v;          // textContent, si innerHTML: salama dhidi ya XSS
      tr.appendChild(td);
    });
    mwili.appendChild(tr);
  });
}

// Pata data ya admin. Ikiwa bangili imeisha (401), rudisha kwenye kuingia.
async function pata(url) {
  const jibu = await fetch(url);
  if (jibu.status === 401) { onyesha(false); return null; }
  return jibu.json();
}

async function pakiaOrders() {
  const orders = await pata("/api/admin/orders");
  if (!orders) return;
  jazaJedwali("orders-mwili", orders.map(function (o) {
    return [o.id, o.simu, o.kifurushi, o.bei, o.njia, o.hali, tarehe(o.created_at)];
  }));
}

async function pakiaVocha() {
  const vocha = await pata("/api/admin/vouchers");
  if (!vocha) return;
  jazaJedwali("vocha-mwili", vocha.map(function (v) {
    return [v.code, v.kifurushi, v.hali, tarehe(v.created_at)];
  }));
}

async function pakiaSessions() {
  const sessions = await pata("/api/admin/sessions");
  if (!sessions) return;
  const sasa = Date.now();
  jazaJedwali("sessions-mwili", sessions.map(function (s) {
    const bado = new Date(s.ends_at).getTime() > sasa;
    const gatewayImejua = s.gateway_until && new Date(s.gateway_until).getTime() >= new Date(s.ends_at).getTime();
    return [
      s.simu, s.mac, s.kasi_mbps, tarehe(s.ends_at),
      bado ? "Ana internet" : "Imeisha",
      !bado ? "-" : (gatewayImejua ? "Imeruhusiwa" : "Inasubiri")
    ];
  }));
}

async function pakiaOutages() {
  const outages = await pata("/api/admin/outages");
  if (!outages) return;
  jazaJedwali("outages-mwili", outages.map(function (o) {
    return [tarehe(o.starts_at), tarehe(o.ends_at), o.note || "", o.applied ? "Ndiyo" : "Hapana"];
  }));
}

async function pakiaVifurushiSelect() {
  const jibu = await fetch("/api/packages");
  const vifurushi = await jibu.json();
  const sel = document.getElementById("vocha-kifurushi");
  sel.textContent = "";
  vifurushi.filter(function (k) { return k.bei > 0; }).forEach(function (k) {
    const op = document.createElement("option");
    op.value = k.id;
    op.textContent = k.jina + " - Tsh " + k.bei.toLocaleString("en-US");
    sel.appendChild(op);
  });
}

async function pakiaBranding() {
  const jibu = await fetch("/api/admin/portal-settings");
  if (jibu.status === 401) { onyesha(false); return; }
  if (!jibu.ok) return;
  const s = await jibu.json();
  document.getElementById("brand-name").value = s.business_name || "";
  document.getElementById("brand-headline").value = s.headline || "";
  document.getElementById("brand-tagline").value = s.tagline || "";
  document.getElementById("brand-welcome").value = s.welcome_message || "";
  document.getElementById("brand-phone").value = s.support_phone || "";
  document.getElementById("brand-email").value = s.support_email || "";
  document.getElementById("brand-color").value = s.primary_color || "#f47b20";
  document.getElementById("brand-theme").value = s.portal_theme || "classic";
  document.getElementById("brand-hero").value = s.hero_image_url || "";
  document.getElementById("brand-video-title").value = s.instruction_video_title || "Jinsi ya kujiunga na HUGO WIFI";
  document.getElementById("brand-video-url").value = s.instruction_video_url || "";
  document.getElementById("promo-active").checked = s.promotion_active === true;
  document.getElementById("promo-title").value = s.promotion_title || "";
  document.getElementById("promo-message").value = s.promotion_message || "";
  document.getElementById("promo-button").value = s.promotion_button_text || "";
  document.getElementById("promo-image-url").value = s.promotion_image_url || "";
  document.getElementById("promo-link").value = s.promotion_link_url || "";
}

async function pakiaAdminPackages() {
  const packages = await pata("/api/admin/packages");
  if (!packages) return;
  const mwili = document.getElementById("packages-mwili");
  mwili.textContent = "";
  packages.forEach(function (k) {
    const tr = document.createElement("tr");
    [k.jina, k.bei === 0 ? "BURE" : "Tsh " + k.bei.toLocaleString("en-US"), mudaLabel(k.duration_minutes),
      k.kasi_mbps + " Mbps", k.active ? "Hai" : "Imezimwa"].forEach(function (thamani) {
      const td = document.createElement("td");
      td.textContent = thamani;
      tr.appendChild(td);
    });

    const actions = document.createElement("td");
    const wrapper = document.createElement("div");
    wrapper.className = "package-row-actions";
    const edit = document.createElement("button");
    edit.type = "button";
    edit.textContent = "Badilisha";
    edit.addEventListener("click", function () { haririPackage(k); });
    wrapper.appendChild(edit);
    actions.appendChild(wrapper);
    tr.appendChild(actions);
    mwili.appendChild(tr);
  });
}

function haririPackage(k) {
  document.getElementById("package-id").value = k.id;
  document.getElementById("package-name").value = k.jina;
  document.getElementById("package-price").value = k.bei;
  document.getElementById("package-duration").value = k.duration_minutes;
  document.getElementById("package-speed").value = k.kasi_mbps;
  document.getElementById("package-active").checked = k.active;
  document.getElementById("package-form-title").textContent = "Badilisha: " + k.jina;
  document.getElementById("kitufe-hifadhi-package").textContent = "Hifadhi mabadiliko";
  document.getElementById("kitufe-cancel-package").hidden = false;
  document.getElementById("kosa-package").hidden = true;
  document.getElementById("ujumbe-package").hidden = true;
  document.getElementById("fomu-package").scrollIntoView({ behavior: "smooth", block: "start" });
}

function safishaPackageForm() {
  const form = document.getElementById("fomu-package");
  form.reset();
  document.getElementById("package-id").value = "";
  document.getElementById("package-form-title").textContent = "Ongeza kifurushi";
  document.getElementById("kitufe-hifadhi-package").textContent = "Hifadhi kifurushi";
  document.getElementById("kitufe-cancel-package").hidden = true;
  document.getElementById("kosa-package").hidden = true;
  document.getElementById("ujumbe-package").hidden = true;
}

function pakiaYote() {
  pakiaMapato();
  pakiaSessions();
  pakiaOrders();
  pakiaVocha();
  pakiaOutages();
  pakiaVifurushiSelect();
  pakiaBranding();
  pakiaAdminPackages();
}

// Kuingia
document.getElementById("fomu-ingia").addEventListener("submit", async function (tukio) {
  tukio.preventDefault();
  kosaIngia.hidden = true;

  const jina = document.getElementById("jina").value;
  const passwordKisanduku = document.getElementById("password");

  try {
    const jibu = await fetch("/api/admin/login", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ jina: jina, password: passwordKisanduku.value })
    });

    if (!jibu.ok) {
      const data = await jibu.json();
      kosaIngia.textContent = data.kosa || "Imeshindwa. Jaribu tena.";
      kosaIngia.hidden = false;
      return;
    }

    passwordKisanduku.value = "";   // futa password kwenye ukurasa
    onyesha(true);
    pakiaYote();

  } catch (e) {
    kosaIngia.textContent = "Server haipatikani.";
    kosaIngia.hidden = false;
  }
});

document.getElementById("fomu-package").addEventListener("submit", async function (tukio) {
  tukio.preventDefault();
  const kosa = document.getElementById("kosa-package");
  const ujumbe = document.getElementById("ujumbe-package");
  kosa.hidden = true;
  ujumbe.hidden = true;

  const id = document.getElementById("package-id").value;
  const data = {
    jina: document.getElementById("package-name").value.trim(),
    bei: Number(document.getElementById("package-price").value),
    durationMinutes: Number(document.getElementById("package-duration").value),
    kasiMbps: Number(document.getElementById("package-speed").value),
    active: document.getElementById("package-active").checked
  };

  try {
    const jibu = await fetch(id ? "/api/admin/packages/" + id : "/api/admin/packages", {
      method: id ? "PUT" : "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(data)
    });
    if (jibu.status === 401) { onyesha(false); return; }
    const majibu = await jibu.json();
    if (!jibu.ok) {
      kosa.textContent = majibu.kosa || "Kifurushi hakikuhifadhiwa.";
      kosa.hidden = false;
      return;
    }
    safishaPackageForm();
    ujumbe.textContent = "Kifurushi kimehifadhiwa. Wateja watakiona kwenye portal baada ya kuifungua upya.";
    ujumbe.hidden = false;
    pakiaAdminPackages();
    pakiaVifurushiSelect();
  } catch (e) {
    kosa.textContent = "Server haipatikani. Kifurushi hakikuhifadhiwa.";
    kosa.hidden = false;
  }
});

document.getElementById("kitufe-cancel-package").addEventListener("click", safishaPackageForm);

// Hadithi ya malipo ya namba ya simu
document.getElementById("fomu-events").addEventListener("submit", async function (tukio) {
  tukio.preventDefault();
  const kosa = document.getElementById("kosa-events");
  kosa.hidden = true;

  const simu = document.getElementById("events-simu").value.trim();
  const jibu = await fetch("/api/admin/events?simu=" + encodeURIComponent(simu));
  if (jibu.status === 401) { onyesha(false); return; }
  const data = await jibu.json();

  if (!jibu.ok) {
    kosa.textContent = data.kosa || "Imeshindwa.";
    kosa.hidden = false;
    return;
  }
  if (data.length === 0) {
    kosa.textContent = "Hakuna rekodi kwa namba hii.";
    kosa.hidden = false;
  }
  jazaJedwali("events-mwili", data.map(function (e) {
    return [tarehe(e.created_at), e.order_id, e.hatua, e.matokeo, e.ujumbe || ""];
  }));
});

// Kutengeneza vocha
document.getElementById("fomu-vocha-admin").addEventListener("submit", async function (tukio) {
  tukio.preventDefault();
  const kosa = document.getElementById("kosa-vocha-admin");
  kosa.hidden = true;

  const packageId = Number(document.getElementById("vocha-kifurushi").value);
  const count = Number(document.getElementById("vocha-idadi").value);

  const jibu = await fetch("/api/admin/vouchers", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ packageId: packageId, count: count })
  });
  if (jibu.status === 401) { onyesha(false); return; }

  const data = await jibu.json();
  if (!jibu.ok) {
    kosa.textContent = data.kosa || "Imeshindwa.";
    kosa.hidden = false;
    return;
  }
  document.getElementById("vocha-matokeo").value = data.codes.join("\n");
  pakiaVocha();
});

// Pakia video ya maelekezo kwenye server; database huhifadhi URL pekee.
document.getElementById("kitufe-pakia-video").addEventListener("click", async function () {
  const input = document.getElementById("brand-video-file");
  const ujumbe = document.getElementById("ujumbe-pakia-video");
  const kitufe = document.getElementById("kitufe-pakia-video");
  const file = input.files[0];
  ujumbe.hidden = true;
  if (!file) {
    ujumbe.className = "kosa";
    ujumbe.textContent = "Chagua faili la video kwanza.";
    ujumbe.hidden = false;
    return;
  }

  const data = new FormData();
  data.append("file", file);
  data.append("title", document.getElementById("brand-video-title").value.trim());
  kitufe.disabled = true;
  kitufe.textContent = "Inapakia video...";
  try {
    const jibu = await fetch("/api/admin/portal-video", { method: "POST", body: data });
    if (jibu.status === 401) { onyesha(false); return; }
    const matokeo = await jibu.json();
    if (!jibu.ok) {
      ujumbe.className = "kosa";
      ujumbe.textContent = matokeo.kosa || "Video haikuweza kupakiwa.";
      ujumbe.hidden = false;
      return;
    }
    document.getElementById("brand-video-url").value = matokeo.url;
    ujumbe.className = "ujumbe-mafanikio";
    ujumbe.textContent = "Video imepakiwa. Bonyeza Hifadhi muonekano ili kuthibitisha mipangilio yako.";
    ujumbe.hidden = false;
  } catch (e) {
    ujumbe.className = "kosa";
    ujumbe.textContent = "Server haipatikani. Video haikupakiwa.";
    ujumbe.hidden = false;
  } finally {
    kitufe.disabled = false;
    kitufe.textContent = "Pakia video";
  }
});

// Hifadhi taarifa za chapa ambazo portal ya wateja itaonyesha.
document.getElementById("fomu-branding").addEventListener("submit", async function (tukio) {
  tukio.preventDefault();
  const kosa = document.getElementById("kosa-branding");
  const ujumbe = document.getElementById("ujumbe-branding");
  kosa.hidden = true;
  ujumbe.hidden = true;

  const mipangilio = {
    businessName: document.getElementById("brand-name").value.trim(),
    headline: document.getElementById("brand-headline").value.trim(),
    tagline: document.getElementById("brand-tagline").value.trim(),
    welcomeMessage: document.getElementById("brand-welcome").value.trim(),
    supportPhone: document.getElementById("brand-phone").value.trim(),
    supportEmail: document.getElementById("brand-email").value.trim(),
    primaryColor: document.getElementById("brand-color").value,
    portalTheme: document.getElementById("brand-theme").value,
    heroImageUrl: document.getElementById("brand-hero").value.trim(),
    instructionVideoTitle: document.getElementById("brand-video-title").value.trim(),
    instructionVideoUrl: document.getElementById("brand-video-url").value.trim()
  };

  try {
    const jibu = await fetch("/api/admin/portal-settings", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(mipangilio)
    });
    if (jibu.status === 401) { onyesha(false); return; }
    const data = await jibu.json();
    if (!jibu.ok) {
      kosa.textContent = data.kosa || "Imeshindwa kuhifadhi.";
      kosa.hidden = false;
      return;
    }
    ujumbe.textContent = "Muonekano umehifadhiwa. Refresh ukurasa wa portal ya mteja kuuona.";
    ujumbe.hidden = false;
  } catch (e) {
    kosa.textContent = "Server haipatikani. Mipangilio haijahifadhiwa.";
    kosa.hidden = false;
  }
});

document.getElementById("kitufe-pakia-promo-image").addEventListener("click", async function () {
  const file = document.getElementById("promo-image-file").files[0];
  const ujumbe = document.getElementById("ujumbe-pakia-promo-image");
  const kitufe = document.getElementById("kitufe-pakia-promo-image");
  ujumbe.hidden = true;
  if (!file) {
    ujumbe.className = "kosa";
    ujumbe.textContent = "Chagua picha kwanza.";
    ujumbe.hidden = false;
    return;
  }

  const form = new FormData();
  form.append("file", file);
  kitufe.disabled = true;
  kitufe.textContent = "Inapakia picha...";
  try {
    const jibu = await fetch("/api/admin/portal-promotion-image", { method: "POST", body: form });
    if (jibu.status === 401) { onyesha(false); return; }
    const data = await jibu.json();
    if (!jibu.ok) {
      ujumbe.className = "kosa";
      ujumbe.textContent = data.kosa || "Picha haikuweza kupakiwa.";
      ujumbe.hidden = false;
      return;
    }
    document.getElementById("promo-image-url").value = data.url;
    ujumbe.className = "ujumbe-mafanikio";
    ujumbe.textContent = "Picha imepakiwa. Hifadhi tangazo ili kuwasha offer.";
    ujumbe.hidden = false;
  } catch (e) {
    ujumbe.className = "kosa";
    ujumbe.textContent = "Server haipatikani. Picha haikupakiwa.";
    ujumbe.hidden = false;
  } finally {
    kitufe.disabled = false;
    kitufe.textContent = "Pakia picha";
  }
});

document.getElementById("fomu-promotion").addEventListener("submit", async function (tukio) {
  tukio.preventDefault();
  const kosa = document.getElementById("kosa-promotion");
  const ujumbe = document.getElementById("ujumbe-promotion");
  kosa.hidden = true;
  ujumbe.hidden = true;

  const promotion = {
    active: document.getElementById("promo-active").checked,
    title: document.getElementById("promo-title").value.trim(),
    message: document.getElementById("promo-message").value.trim(),
    buttonText: document.getElementById("promo-button").value.trim(),
    imageUrl: document.getElementById("promo-image-url").value.trim(),
    linkUrl: document.getElementById("promo-link").value.trim()
  };

  try {
    const jibu = await fetch("/api/admin/portal-promotion", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(promotion)
    });
    if (jibu.status === 401) { onyesha(false); return; }
    const data = await jibu.json();
    if (!jibu.ok) {
      kosa.textContent = data.kosa || "Tangazo halikuhifadhiwa.";
      kosa.hidden = false;
      return;
    }
    ujumbe.textContent = promotion.active
      ? "Tangazo limehifadhiwa na litaonekana kwenye portal ya mteja."
      : "Tangazo limehifadhiwa na limezimwa.";
    ujumbe.hidden = false;
  } catch (e) {
    kosa.textContent = "Server haipatikani. Tangazo halikuhifadhiwa.";
    kosa.hidden = false;
  }
});

// Futa vocha zilizotumika pekee; historia ya oda na malipo haifutwi.
document.getElementById("kitufe-futa-vocha-zilizotumika").addEventListener("click", async function () {
  const ujumbe = document.getElementById("ujumbe-futa-vocha");
  ujumbe.hidden = true;

  if (!window.confirm("Una uhakika? Vocha zote zilizotumika zitafutwa. Oda na historia ya malipo vitabaki.")) {
    return;
  }

  try {
    const jibu = await fetch("/api/admin/vouchers/used", { method: "DELETE" });
    if (jibu.status === 401) { onyesha(false); return; }
    const data = await jibu.json();
    if (!jibu.ok) {
      ujumbe.textContent = data.kosa || "Vocha hazikufutika.";
      ujumbe.hidden = false;
      return;
    }
    ujumbe.textContent = "Vocha zilizofutwa: " + data.deleted + ". Historia ya oda na malipo imehifadhiwa.";
    ujumbe.hidden = false;
    pakiaVocha();
  } catch (e) {
    ujumbe.textContent = "Server haipatikani. Vocha hazijafutwa.";
    ujumbe.hidden = false;
  }
});

// Kutoka
document.getElementById("kitufe-toka").addEventListener("click", async function () {
  await fetch("/api/admin/logout", { method: "POST" });
  onyesha(false);
});

// Ukurasa ukifunguka: je, tayari ameingia?
(async function () {
  const jibu = await fetch("/api/admin/me");
  if (jibu.ok) {
    onyesha(true);
    pakiaYote();
  } else {
    onyesha(false);
  }
})();
