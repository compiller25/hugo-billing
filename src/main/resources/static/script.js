/* Portal ya mteja. Inaongea na server kupitia /api/... tu.
   Bei haitumwi kamwe: server inaisoma kwenye database. */

const KUULIZA_MS = 3000;       // uliza hali ya malipo kila sekunde 3
const MARA_ZA_KUULIZA = 100;   // karibu dakika 5, kisha tunakata tamaa

/* ---------- 1. SKRINI MOJA KWA WAKATI ---------- */

const skriniZote = [
  "skrini-vifurushi",
  "skrini-subiri",
  "skrini-mafanikio",
  "skrini-kushindwa"
];

let skriniSasa = "skrini-vifurushi";

function onyesha(jina) {
  skriniSasa = jina;
  skriniZote.forEach(function (id) {
    document.getElementById(id).hidden = (id !== jina);
  });
  // Vocha na "tafuta malipo" zinaonekana mwanzoni na malipo yakishindwa tu
  const zaidi = (jina === "skrini-vifurushi" || jina === "skrini-kushindwa");
  document.getElementById("skrini-vocha").hidden = !zaidi;
  document.getElementById("skrini-tafuta").hidden = !zaidi;
  document.getElementById("skrini-maelekezo").hidden = !zaidi;
  const tangazo = document.getElementById("skrini-tangazo");
  tangazo.hidden = !zaidi || tangazo.dataset.active !== "true";
}

/* ---------- 2. VIFAA VIDOGO ---------- */

function toaKosa(kipengeleId, ujumbe) {
  const k = document.getElementById(kipengeleId);
  k.textContent = ujumbe;
  k.hidden = false;
}

function futaKosa(kipengeleId) {
  document.getElementById(kipengeleId).hidden = true;
}

// MAC ya mteja: Omada inaiweka kwenye anwani kama ?clientMac=...
// Kwa majaribio ya PC (hakuna Omada) tunatumia MAC ya mfano.
function pataMac() {
  const params = new URLSearchParams(window.location.search);
  const mac = params.get("clientMac") || "AA:BB:CC:DD:EE:99";
  return mac.replace(/-/g, ":").toUpperCase();
}

const SIMU_SAHIHI = /^0[67]\d{8}$/;

function badilishaAinaKifurushi() {
  const chaguo = document.querySelector('input[name="kifurushi"]:checked');
  const kitufe = document.getElementById("kitufe-lipa");
  const kichwa = document.getElementById("kichwa-simu");
  const maelezo = document.getElementById("maelezo-simu");
  const niBure = chaguo && Number(chaguo.value) === 0;
  kitufe.textContent = niBure ? "Anza bure" : "Lipa sasa";
  kichwa.textContent = niBure ? "Namba yako ya simu" : "Namba ya malipo";
  maelezo.textContent = niBure
    ? "Namba ya simu inahitajika kuanzisha trial ya bure."
    : "Namba ya simu (M-Pesa, Mixx, Airtel, Halopesa)";
}

function rangiIliyobadilishwa(hex, factor, lighten) {
  const n = Number.parseInt(hex.slice(1), 16);
  const channels = [(n >> 16) & 255, (n >> 8) & 255, n & 255].map(function (c) {
    return Math.round(lighten ? c + (255 - c) * factor : c * factor);
  });
  return "#" + channels.map(function (c) { return c.toString(16).padStart(2, "0"); }).join("");
}

function onyeshaJinaLaBiashara(jina) {
  const kichwa = document.getElementById("portal-brand-name");
  kichwa.textContent = jina;
}

async function pakiaMipangilioPortal() {
  try {
    const jibu = await fetch("/api/portal-settings");
    if (!jibu.ok) return;
    const s = await jibu.json();

    onyeshaJinaLaBiashara(s.business_name || "HUGO WIFI");
    document.getElementById("footer-brand-name").textContent = s.business_name || "HUGO WIFI";
    document.getElementById("portal-headline").textContent = s.headline || "Chagua kifurushi na uunganishe kifaa chako.";
    document.getElementById("portal-tagline").textContent = s.tagline || "";
    document.getElementById("portal-tagline").hidden = !s.tagline;
    document.getElementById("portal-welcome").textContent = s.welcome_message || "";
    document.getElementById("portal-welcome").hidden = !s.welcome_message;
    document.title = (s.business_name || "HUGO WIFI") + " - Nunua Kifurushi";

    const color = /^#[0-9a-f]{6}$/i.test(s.primary_color || "") ? s.primary_color : "#f47b20";
    const root = document.documentElement;
    root.style.setProperty("--machungwa", color);
    root.style.setProperty("--machungwa-giza", rangiIliyobadilishwa(color, 0.78, false));
    root.style.setProperty("--machungwa-hafifu", rangiIliyobadilishwa(color, 0.9, true));
    document.body.dataset.theme = ["classic", "aurora", "ticket", "vibrant"].includes(s.portal_theme)
      ? s.portal_theme : "classic";

    pakiaVideoYaMaelekezo(
      s.instruction_video_title || "Jinsi ya kujiunga na " + (s.business_name || "HUGO WIFI"),
      s.instruction_video_url || ""
    );
    pakiaTangazo(s);

    if (s.hero_image_url) {
      try {
        const picha = new URL(s.hero_image_url);
        if (picha.protocol === "https:") {
          root.style.setProperty("--portal-hero-image", "url(\"" + picha.href + "\")");
          document.querySelector("header").classList.add("has-hero");
        }
      } catch (e) { /* ignore invalid optional image URL */ }
    }

    const simu = (s.support_phone || "").trim();
    const email = (s.support_email || "").trim();
    const linkSimu = document.getElementById("portal-support-phone");
    const linkEmail = document.getElementById("portal-support-email");
    const separator = document.getElementById("portal-support-separator");
    linkSimu.hidden = !simu;
    linkEmail.hidden = !email;
    separator.hidden = !simu || !email;
    if (simu) {
      linkSimu.textContent = simu;
      linkSimu.href = "tel:" + simu.replace(/[^\d+]/g, "");
    }
    if (email) {
      linkEmail.textContent = email;
      linkEmail.href = "mailto:" + email;
    }
    document.getElementById("portal-support").hidden = !simu && !email;
  } catch (e) {
    console.error("Imeshindwa kupakia muonekano wa portal:", e);
  }
}

function pakiaTangazo(settings) {
  const eneo = document.getElementById("skrini-tangazo");
  const active = settings.promotion_active === true;
  eneo.dataset.active = active ? "true" : "false";
  document.getElementById("portal-promo-title").textContent = settings.promotion_title || "";
  document.getElementById("portal-promo-message").textContent = settings.promotion_message || "";

  const media = document.getElementById("portal-promo-media");
  const image = document.getElementById("portal-promo-image");
  const imageValue = (settings.promotion_image_url || "").trim();
  media.hidden = true;
  image.removeAttribute("src");
  if (imageValue) {
    try {
      const imageUrl = new URL(imageValue, window.location.origin);
      const localMedia = imageUrl.origin === window.location.origin
        && /^\/media\/[A-Za-z0-9-]+\.(png|jpe?g|webp)$/i.test(imageUrl.pathname);
      if (localMedia || (imageUrl.protocol === "https:" && /\.(png|jpe?g|webp)$/i.test(imageUrl.pathname))) {
        image.src = imageUrl.href;
        media.hidden = false;
      }
    } catch (e) { /* leave the optional image hidden */ }
  }

  const link = document.getElementById("portal-promo-link");
  const linkValue = (settings.promotion_link_url || "").trim();
  link.hidden = true;
  link.removeAttribute("href");
  if (linkValue) {
    try {
      const target = new URL(linkValue);
      if (target.protocol === "https:") {
        link.href = target.href;
        link.target = "_blank";
        link.rel = "noopener noreferrer";
        link.textContent = settings.promotion_button_text || "Tazama zaidi";
        link.hidden = false;
      }
    } catch (e) { /* invalid optional link stays hidden */ }
  }

  eneo.hidden = !active || !(skriniSasa === "skrini-vifurushi" || skriniSasa === "skrini-kushindwa");
}

function pakiaVideoYaMaelekezo(title, videoUrl) {
  const kichwa = document.getElementById("portal-video-title");
  const ujumbe = document.getElementById("portal-video-message");
  const eneo = document.getElementById("portal-video-frame");
  kichwa.textContent = title;
  eneo.textContent = "";
  eneo.hidden = true;
  ujumbe.hidden = false;

  if (!videoUrl) {
    ujumbe.textContent = "Video ya maelekezo itaongezwa hapa hivi karibuni.";
    return;
  }

  try {
    const url = new URL(videoUrl, window.location.origin);
    const niYaNdani = url.origin === window.location.origin && url.pathname.startsWith("/media/");
    if (url.protocol !== "https:" && !niYaNdani) throw new Error("HTTPS inahitajika");

    const host = url.hostname.toLowerCase();
    const youtubeHosts = ["youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be", "www.youtu.be",
      "youtube-nocookie.com", "www.youtube-nocookie.com"];
    if (youtubeHosts.includes(host)) {
      let videoId = "";
      if (host.endsWith("youtu.be")) {
        videoId = url.pathname.split("/").filter(Boolean)[0] || "";
      } else if (url.pathname.startsWith("/embed/")) {
        videoId = url.pathname.split("/")[2] || "";
      } else {
        videoId = url.searchParams.get("v") || "";
      }
      if (!/^[A-Za-z0-9_-]{6,20}$/.test(videoId)) throw new Error("Kiungo cha YouTube si sahihi");

      const iframe = document.createElement("iframe");
      iframe.src = "https://www.youtube-nocookie.com/embed/" + videoId;
      iframe.title = title;
      iframe.loading = "lazy";
      iframe.allow = "accelerometer; encrypted-media; gyroscope; picture-in-picture; web-share";
      iframe.allowFullscreen = true;
      iframe.referrerPolicy = "strict-origin-when-cross-origin";
      eneo.appendChild(iframe);
    } else if ((niYaNdani || url.protocol === "https:") && /\.(mp4|webm|ogg)$/i.test(url.pathname)) {
      const video = document.createElement("video");
      video.src = url.href;
      video.controls = true;
      video.playsInline = true;
      video.preload = "metadata";
      video.setAttribute("aria-label", title);
      eneo.appendChild(video);
    } else {
      throw new Error("Aina ya video haitambuliki");
    }

    ujumbe.hidden = true;
    eneo.hidden = false;
  } catch (e) {
    ujumbe.textContent = "Kiungo cha video hakionekani. Tumia YouTube au faili la MP4, WebM au OGG kupitia HTTPS.";
  }
}

// Tuma JSON kwa server, rudisha { ok, status, data }
async function tuma(url, data) {
  const jibu = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(data)
  });
  let mwili = {};
  try { mwili = await jibu.json(); } catch (e) { /* hakuna JSON */ }
  return { ok: jibu.ok, status: jibu.status, data: mwili };
}

/* ---------- 3. VIFURUSHI KUTOKA DATABASE ---------- */

async function pakiaVifurushi() {
  const eneo = document.getElementById("orodha-vifurushi");

  try {
    const jibu = await fetch("/api/packages");
    if (!jibu.ok) {
      throw new Error("Server imejibu " + jibu.status);
    }
    const vifurushi = await jibu.json();

    eneo.textContent = "";

    vifurushi.forEach(function (k) {
      const kisanduku = document.createElement("div");
      kisanduku.className = "kifurushi";

      const radio = document.createElement("input");
      radio.type = "radio";
      radio.name = "kifurushi";
      radio.id = "k" + k.id;
      radio.value = k.bei;
      radio.dataset.id = k.id;
      radio.dataset.durationMinutes = k.duration_minutes;
      radio.addEventListener("change", badilishaAinaKifurushi);

      const label = document.createElement("label");
      label.htmlFor = radio.id;
      const jina = document.createElement("span");
      jina.className = "kifurushi-jina";
      jina.textContent = k.jina;
      const bei = document.createElement("span");
      bei.className = "kifurushi-bei";
      bei.textContent = k.bei === 0 ? "BURE" : "Tsh " + k.bei.toLocaleString("en-US");
      label.append(jina, bei);

      kisanduku.appendChild(radio);
      kisanduku.appendChild(label);
      eneo.appendChild(kisanduku);
    });

  } catch (kosa) {
    eneo.textContent = "Imeshindwa kupakia vifurushi. Jaribu tena.";
    console.error(kosa);
  }
}

/* ---------- 4. KUSUBIRI MALIPO ---------- */

async function subiriMalipo(orderId) {
  for (let jaribio = 0; jaribio < MARA_ZA_KUULIZA; jaribio++) {
    await new Promise(function (r) { setTimeout(r, KUULIZA_MS); });

    try {
      const jibu = await fetch("/api/orders/" + orderId);
      if (!jibu.ok) continue;
      const data = await jibu.json();

      if (data.hali === "paid") {
        document.getElementById("ujumbe-mafanikio-mteja").textContent = "Malipo yamepokelewa. Sasa unaweza kutumia intaneti.";
        onyesha("skrini-mafanikio");
        return;
      }
      if (data.hali === "failed" || data.hali === "expired") {
        onyesha("skrini-kushindwa");
        return;
      }
    } catch (e) {
      // server haipatikani kwa muda, jaribu tena
    }
  }
  onyesha("skrini-kushindwa");
}

/* ---------- 5. LIPA SASA ---------- */

let inatuma = false;

document.getElementById("fomu-malipo").addEventListener("submit", async function (tukio) {
  tukio.preventDefault();
  if (inatuma) return;              // usibonyeze mara mbili
  futaKosa("kosa");

  const chaguo = document.querySelector('input[name="kifurushi"]:checked');
  const simu = document.getElementById("simu").value.trim();

  if (!chaguo) {
    toaKosa("kosa", "Chagua kifurushi kwanza.");
    return;
  }
  if (!SIMU_SAHIHI.test(simu)) {
    toaKosa("kosa", "Namba ya simu si sahihi. Mfano: 0712345678");
    return;
  }

  inatuma = true;
  try {
    const r = await tuma("/api/orders", {
      packageId: Number(chaguo.dataset.id),
      simu: simu,
      mac: pataMac()
    });
    if (!r.ok) {
      toaKosa("kosa", r.data.kosa || "Imeshindwa. Jaribu tena.");
      return;
    }
    if (r.data.hali === "paid") {
      document.getElementById("ujumbe-mafanikio-mteja").textContent = "Kifurushi cha bure kimewashwa. Sasa unaweza kujaribu intaneti.";
      onyesha("skrini-mafanikio");
      return;
    }
    onyesha("skrini-subiri");
    subiriMalipo(r.data.orderId);

  } catch (e) {
    toaKosa("kosa", "Server haipatikani. Jaribu tena.");
  } finally {
    inatuma = false;
  }
});

document.getElementById("kitufe-rudi").addEventListener("click", function () {
  onyesha("skrini-vifurushi");
});

/* ---------- 6. VOCHA ---------- */

document.getElementById("fomu-vocha").addEventListener("submit", async function (tukio) {
  tukio.preventDefault();
  futaKosa("kosa-vocha");

  const code = document.getElementById("vocha-code").value.trim();
  const simu = document.getElementById("vocha-simu").value.trim();

  if (!SIMU_SAHIHI.test(simu)) {
    toaKosa("kosa-vocha", "Namba ya simu si sahihi. Mfano: 0712345678");
    return;
  }

  try {
    const r = await tuma("/api/vouchers/redeem", { code: code, simu: simu, mac: pataMac() });
    if (!r.ok) {
      toaKosa("kosa-vocha", r.data.kosa || "Imeshindwa. Jaribu tena.");
      return;
    }
    onyesha("skrini-mafanikio");
  } catch (e) {
    toaKosa("kosa-vocha", "Server haipatikani. Jaribu tena.");
  }
});

/* ---------- 7. UMESHALIPA LAKINI HUJAUNGANISHWA ---------- */

document.getElementById("fomu-tafuta").addEventListener("submit", async function (tukio) {
  tukio.preventDefault();
  futaKosa("kosa-tafuta");

  const simu = document.getElementById("tafuta-simu").value.trim();
  const ref = document.getElementById("muamala").value.trim();

  if (!SIMU_SAHIHI.test(simu)) {
    toaKosa("kosa-tafuta", "Namba ya simu si sahihi. Mfano: 0712345678");
    return;
  }

  try {
    const r = await tuma("/api/payments/claim", { simu: simu, ref: ref, mac: pataMac() });
    if (!r.ok) {
      toaKosa("kosa-tafuta", r.data.kosa || "Imeshindwa. Jaribu tena.");
      return;
    }
    onyesha("skrini-mafanikio");
  } catch (e) {
    toaKosa("kosa-tafuta", "Server haipatikani. Jaribu tena.");
  }
});

/* ---------- 8. UKURASA UKIFUNGUKA ---------- */
onyesha("skrini-vifurushi");
onyeshaJinaLaBiashara(document.getElementById("portal-brand-name").textContent);
pakiaMipangilioPortal();
pakiaVifurushi();
