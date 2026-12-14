import { Injectable, inject } from '@angular/core';
import { CountryFlagService } from './country-flag.service';

export interface PosterFighter {
  name: string;
  nationality?: string;
  photoUrl?: string;
  champion?: boolean;
  mediaRank?: number | null;
  metaRank?: number | null;
}

export interface PosterFight {
  boutType: string;
  division?: string;
  titleFight?: boolean;
  interimTitle?: boolean;
  fighterA: PosterFighter;
  fighterB: PosterFighter;
}

export interface PosterCardData {
  name: string;
  type?: string;
  eventDate?: string;
  city?: string;
  country?: string;
  arenaName?: string;
  fights: PosterFight[];
}

interface PosterTheme {
  id: string;
  label: string;
  labelEn: string;
  dark: boolean;
  accent: string;
  secondary: string;
  bgBase: string;
  bgGradient: string;
  textMain: string;
  textSub: string;
  divider: string;
  artStyle: 'ufc-331-pop' | 'ufc-316-ember' | 'fn-skyline-gold' | 'fn-arena-perspective' | 'octagon-gold' | 'brazil-kinetic';
}

const POSTER_THEMES: PosterTheme[] = [
  {
    id: 'fn-arena-perspective',
    label: 'Arena Perspectiva',
    labelEn: 'Arena Perspective',
    dark: true,
    accent: '#f43f5e',
    secondary: '#6366f1',
    bgBase: '#120d26',
    bgGradient: 'radial-gradient(ellipse at 50% 0%, rgba(244,114,182,0.42) 0%, rgba(99,102,241,0.22) 38%, transparent 68%), radial-gradient(circle at 18% 45%, rgba(220,38,38,0.28), transparent 45%), linear-gradient(180deg, #2a183b 0%, #1c1b42 42%, #0c1022 100%)',
    textMain: '#ffffff',
    textSub: '#e2e8f0',
    divider: 'rgba(255,255,255,0.22)',
    artStyle: 'fn-arena-perspective',
  },
  {
    id: 'fn-skyline-gold',
    label: 'Skyline Dourado',
    labelEn: 'Gold Skyline',
    dark: true,
    accent: '#f59e0b',
    secondary: '#fbbf24',
    bgBase: '#060608',
    bgGradient: 'radial-gradient(ellipse at 50% 34%, rgba(217,119,6,0.28) 0%, rgba(120,53,15,0.14) 38%, transparent 65%), linear-gradient(90deg, #040406 0%, #14100a 50%, #040406 100%)',
    textMain: '#ffffff',
    textSub: '#d1d5db',
    divider: 'rgba(245,158,11,0.26)',
    artStyle: 'fn-skyline-gold',
  },
  {
    id: 'ufc-331-pop',
    label: 'PPV Vibrante 331',
    labelEn: 'Vibrant PPV 331',
    dark: true,
    accent: '#facc15',
    secondary: '#ec4899',
    bgBase: '#2e1065',
    bgGradient: 'linear-gradient(180deg, #1e1b4b 0%, #5b21b6 26%, #9d174d 54%, #ea580c 80%, #eab308 100%)',
    textMain: '#ffffff',
    textSub: '#f8fafc',
    divider: 'rgba(255,255,255,0.28)',
    artStyle: 'ufc-331-pop',
  },
  {
    id: 'ufc-316-ember',
    label: 'Brasas 316',
    labelEn: 'Crimson Embers 316',
    dark: true,
    accent: '#eab308',
    secondary: '#dc2626',
    bgBase: '#070506',
    bgGradient: 'radial-gradient(circle at 0% 25%, rgba(220,38,38,0.42), transparent 36%), radial-gradient(circle at 100% 30%, rgba(220,38,38,0.42), transparent 36%), radial-gradient(circle at 5% 80%, rgba(185,28,28,0.36), transparent 38%), radial-gradient(circle at 95% 82%, rgba(185,28,28,0.36), transparent 38%), linear-gradient(180deg, #0b0607 0%, #060608 55%, #0d0506 100%)',
    textMain: '#ffffff',
    textSub: '#cbd5e1',
    divider: 'rgba(220,38,38,0.30)',
    artStyle: 'ufc-316-ember',
  },
  {
    id: 'octagon-gold',
    label: 'Ouro Las Vegas',
    labelEn: 'Vegas Gold PPV',
    dark: true,
    accent: '#eab308',
    secondary: '#f59e0b',
    bgBase: '#090a0f',
    bgGradient: 'radial-gradient(circle at 50% 12%, rgba(234,179,8,0.26), transparent 54%), linear-gradient(180deg, #0b0c12 0%, #11131c 52%, #07080c 100%)',
    textMain: '#f9fafb',
    textSub: '#cbd5e1',
    divider: 'rgba(234,179,8,0.28)',
    artStyle: 'octagon-gold',
  },
  {
    id: 'brazil-kinetic',
    label: 'Arena Brasil',
    labelEn: 'Brazil Kinetic',
    dark: false,
    accent: '#16a34a',
    secondary: '#eab308',
    bgBase: '#f8fafc',
    bgGradient: 'radial-gradient(circle at 12% 18%, rgba(22,163,74,0.18), transparent 45%), radial-gradient(circle at 88% 82%, rgba(234,179,8,0.20), transparent 45%), linear-gradient(180deg, #ffffff 0%, #f1f8f4 100%)',
    textMain: '#0b0d12',
    textSub: '#334155',
    divider: 'rgba(22,163,74,0.22)',
    artStyle: 'brazil-kinetic',
  },
];

@Injectable({ providedIn: 'root' })
export class CardPosterPdfService {
  private readonly flags = inject(CountryFlagService);
  private lastThemeIndex = -1;

  openPosterPdf(card: PosterCardData, lang: 'pt' | 'en' = 'pt'): void {
    let nextIdx = Math.floor(Math.random() * POSTER_THEMES.length);
    if (POSTER_THEMES.length > 1 && nextIdx === this.lastThemeIndex) {
      nextIdx = (nextIdx + 1) % POSTER_THEMES.length;
    }
    this.lastThemeIndex = nextIdx;

    const html = this.buildPosterHtml(card, POSTER_THEMES[nextIdx], lang);
    const win = window.open('', '_blank', 'width=1020,height=1300');
    if (!win) {
      alert('Permita pop-ups para visualizar e baixar o PDF do card.');
      return;
    }
    win.document.open();
    win.document.write(html);
    win.document.close();
  }

  private buildPosterHtml(card: PosterCardData, initialTheme: PosterTheme, lang: 'pt' | 'en'): string {
    const sorted = [...(card.fights || [])].sort((a, b) => this.boutRank(a.boutType) - this.boutRank(b.boutType));
    const mainAll = sorted.filter((f) => ['MAIN_EVENT', 'CO_MAIN_EVENT', 'MAIN_CARD'].includes(f.boutType));
    const prelims = sorted.filter((f) => f.boutType === 'PRELIMS');
    const early = sorted.filter((f) => f.boutType === 'EARLY_PRELIMS');

    const featured = mainAll.slice(0, 2);
    const mainRest = mainAll.slice(2);

    const dateBadge = this.formatPosterDate(card.eventDate, lang);
    const locationLine = [card.arenaName, card.city, card.country].filter(Boolean).join(' · ');
    const eventTag = card.type === 'FIGHT_NIGHT' ? 'UFC FIGHT NIGHT' : 'PAY-PER-VIEW';
    const lblMain = lang === 'en' ? 'MAIN CARD' : 'CARD PRINCIPAL';
    const lblPrelims = lang === 'en' ? 'PRELIMINARY CARD' : 'CARD PRELIMINAR';
    const lblEarly = lang === 'en' ? 'EARLY PRELIMS' : 'PRELIMINARES INICIAIS';
    const lblPrint = lang === 'en' ? 'Save / Print PDF' : 'Salvar / Imprimir PDF';
    const lblClose = lang === 'en' ? 'Close' : 'Fechar';
    const lblPick = lang === 'en' ? 'Designer Theme:' : 'Fundo Temático:';
    const lblRandom = lang === 'en' ? 'New Random Art' : 'Novo Fundo';
    const lblUpload = lang === 'en' ? 'Upload Background' : 'Enviar Fundo';
    const themesJson = JSON.stringify(POSTER_THEMES);
    const allArtworks = Object.fromEntries(
      POSTER_THEMES.map((t) => [t.id, this.renderDesignerArtwork(t, card.name)]),
    );
    const artworksJson = JSON.stringify(allArtworks);

    return `<!doctype html>
<html lang="${lang === 'en' ? 'en' : 'pt-BR'}">
<head>
<meta charset="utf-8" />
<title>${this.esc(card.name)} — Poster Oficial</title>
<link rel="preconnect" href="https://fonts.googleapis.com" />
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
<link href="https://fonts.googleapis.com/css2?family=Barlow+Condensed:ital,wght@0,600;0,700;0,800;1,700;1,800;1,900&family=Inter:wght@500;600;700&display=swap" rel="stylesheet" />
<style>
  @page { size: A4 portrait; margin: 5mm; }
  * { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }
  :root {
    --theme-accent: ${initialTheme.accent};
    --theme-secondary: ${initialTheme.secondary};
    --poster-bg: ${initialTheme.bgGradient};
    --poster-base: ${initialTheme.bgBase};
    --text-main: ${initialTheme.textMain};
    --text-sub: ${initialTheme.textSub};
    --divider: ${initialTheme.divider};
  }
  body {
    margin: 0;
    background: #14161c;
    color: var(--text-main);
    font-family: 'Barlow Condensed', 'Arial Narrow', Impact, sans-serif;
  }

  .toolbar {
    position: sticky;
    top: 0;
    z-index: 50;
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    padding: 10px 18px;
    background: #0d0e12;
    border-bottom: 1px solid rgba(255,255,255,.12);
    color: #f3f4f6;
    font-family: 'Inter', sans-serif;
    font-size: 12px;
  }
  .theme-picker { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
  .theme-dot {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    background: #1d2028;
    color: #e5e7eb;
    border: 1px solid rgba(255,255,255,.15);
    border-radius: 999px;
    padding: 4px 10px;
    cursor: pointer;
    font-size: 11px;
    font-weight: 600;
  }
  .theme-dot.active { border-color: #fff; background: #2b303d; }
  .btn-random {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    background: linear-gradient(135deg, #2563eb, #1d4ed8);
    color: #fff;
    border: 0;
    border-radius: 999px;
    padding: 5px 11px;
    cursor: pointer;
    font-size: 11px;
    font-weight: 700;
  }
  .swatch { width: 10px; height: 10px; border-radius: 50%; display: inline-block; }
  .btn-upload {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    background: #14532d;
    color: #dcfce7;
    border: 1px solid rgba(74,222,128,0.4);
    border-radius: 999px;
    padding: 4px 11px;
    cursor: pointer;
    font-size: 11px;
    font-weight: 700;
  }
  .user-bg-list { display: inline-flex; align-items: center; gap: 5px; flex-wrap: wrap; }
  .user-bg-chip {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    background: #1d2028;
    color: #f3f4f6;
    border: 1px solid rgba(255,255,255,0.2);
    border-radius: 999px;
    padding: 3px 8px;
    font-size: 11px;
    font-weight: 600;
    cursor: pointer;
  }
  .user-bg-chip.active { border-color: #4ade80; background: #14532d; }
  .user-bg-thumb { width: 14px; height: 14px; border-radius: 3px; object-fit: cover; }
  .user-bg-del { background: transparent; border: 0; color: #fca5a5; cursor: pointer; font-weight: 800; padding: 0 2px; font-size: 12px; line-height: 1; }
  .custom-color { display: inline-flex; align-items: center; gap: 5px; background: #1d2028; padding: 3px 8px; border-radius: 999px; border: 1px solid rgba(255,255,255,.15); }
  .custom-color input { width: 22px; height: 18px; border: 0; padding: 0; background: transparent; cursor: pointer; }
  .toolbar-actions { display: flex; gap: 8px; }
  .btn-print { background: linear-gradient(135deg, #e10600, #b80500); color: #fff; border: 0; padding: 8px 16px; border-radius: 7px; font-weight: 700; cursor: pointer; font-size: 12.5px; }
  .btn-close { background: #23262f; color: #e5e7eb; border: 1px solid rgba(255,255,255,.15); padding: 8px 12px; border-radius: 7px; cursor: pointer; font-size: 12.5px; }

  .sheet-wrap { padding: 16px 12px 26px; display: flex; justify-content: center; }

  .poster {
    position: relative;
    width: 100%;
    max-width: 800px;
    background-color: var(--poster-base);
    background-image: var(--poster-bg);
    color: var(--text-main);
    box-shadow: 0 24px 60px rgba(0, 0, 0, 0.55);
    border: 1px solid rgba(255,255,255,0.14);
    overflow: hidden;
  }
  .poster-custom-bg {
    position: absolute;
    inset: 0;
    background-size: cover;
    background-position: center;
    background-repeat: no-repeat;
    z-index: 0;
    display: none;
  }
  .poster-custom-bg::after {
    content: '';
    position: absolute;
    inset: 0;
    background: linear-gradient(180deg, rgba(0,0,0,0.22) 0%, rgba(0,0,0,0.34) 100%);
  }
  .poster-art {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    pointer-events: none;
    z-index: 0;
  }
  .poster-art svg {
    width: 100%;
    height: 100%;
    display: block;
  }
  .poster-inner { position: relative; z-index: 1; display: flex; flex-direction: column; }

  .hero-3col {
    display: grid;
    grid-template-columns: 1fr auto 1fr;
    align-items: start;
    gap: 10px;
    padding: 14px 18px 8px;
  }
  .hero-center {
    display: flex;
    flex-direction: column;
    align-items: center;
    text-align: center;
    min-width: 190px;
  }
  .center-shield {
    background: #050507;
    color: #fff;
    padding: 14px 22px 12px;
    text-align: center;
    width: 100%;
    border: 1px solid rgba(255,255,255,0.18);
    border-bottom: 3px solid var(--theme-accent);
    box-shadow: 0 10px 24px rgba(0,0,0,0.45);
  }
  .event-title {
    font-size: 30px;
    font-weight: 900;
    font-style: italic;
    letter-spacing: .03em;
    text-transform: uppercase;
    line-height: .94;
    color: var(--theme-accent);
  }
  .event-type-sub {
    margin-top: 3px;
    font-size: 10px;
    font-weight: 700;
    letter-spacing: .16em;
    text-transform: uppercase;
    color: #cbd5e1;
  }
  .hero-main-label {
    margin-top: 12px;
    font-size: 20px;
    font-weight: 900;
    letter-spacing: .06em;
    text-transform: uppercase;
    color: var(--text-main);
    text-shadow: 0 2px 10px rgba(0,0,0,0.55);
  }
  .hero-sub-meta {
    margin-top: 2px;
    font-family: 'Inter', sans-serif;
    font-size: 9.5px;
    font-weight: 700;
    letter-spacing: .08em;
    text-transform: uppercase;
    color: var(--text-sub);
  }

  .hero-3col .bout-card { padding: 0; }
  .hero-3col .fighter-slot { width: 102px; height: 128px; }
  .hero-3col .bout-names { font-size: 20px; margin-top: 5px; }
  .hero-3col .bout-div { font-size: 9.5px; }

  .featured-single {
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 12px 18px 8px;
    gap: 10px;
  }
  .featured-single .fighter-slot { width: 112px; height: 138px; }
  .featured-single .bout-names { font-size: 23px; }

  /* Single-row adaptive grids matching official UFC 4-col / N-col rows */
  .adaptive-row {
    display: grid;
    gap: 10px;
    padding: 8px 16px 10px;
    align-items: start;
  }
  .adaptive-row .bout-card { min-width: 0; }
  .adaptive-row .photos { gap: 3px; }
  .adaptive-row.cols-1 .fighter-slot,
  .adaptive-row.cols-2 .fighter-slot,
  .adaptive-row.cols-3 .fighter-slot { width: 82px; height: 102px; }
  .adaptive-row.cols-4 .fighter-slot { width: 72px; height: 90px; }
  .adaptive-row.cols-5 .fighter-slot { width: 58px; height: 74px; }
  .adaptive-row.cols-6 .fighter-slot { width: 48px; height: 62px; }

  .adaptive-row.cols-4 .bout-names { font-size: 13.5px; }
  .adaptive-row.cols-5 .bout-names { font-size: 11.5px; }
  .adaptive-row.cols-6 .bout-names { font-size: 10px; }
  .adaptive-row.cols-5 .bout-div,
  .adaptive-row.cols-6 .bout-div { font-size: 7.5px; }
  .adaptive-row.cols-5 .flag-pill img,
  .adaptive-row.cols-6 .flag-pill img { width: 13px !important; height: 9px !important; }

  .bout-card { text-align: center; display: flex; flex-direction: column; align-items: center; }
  .photos { display: flex; align-items: flex-end; justify-content: center; gap: 5px; width: 100%; position: relative; }
  .fighter-slot {
    position: relative;
    width: 82px;
    height: 102px;
    background: linear-gradient(180deg, rgba(12,14,20,0.42) 0%, rgba(12,14,20,0.72) 100%);
    border: 1px solid rgba(255,255,255,0.52);
    overflow: hidden;
    flex-shrink: 0;
  }
  .fighter-slot img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    object-position: top center;
    display: block;
  }
  .flag-pill {
    position: absolute;
    bottom: 2px;
    left: 2px;
    display: inline-flex;
    align-items: center;
    box-shadow: 0 1px 4px rgba(0,0,0,0.65);
    border: 1px solid rgba(255,255,255,0.6);
    line-height: 0;
  }
  .fighter-slot.corner-b .flag-pill {
    left: auto;
    right: 2px;
  }
  .flag-pill img {
    width: 19px !important;
    height: 13px !important;
    object-fit: cover !important;
    display: block;
  }
  .hero-3col .flag-pill img,
  .featured-single .flag-pill img {
    width: 24px !important;
    height: 16px !important;
  }
  .flag-code {
    background: rgba(10,12,18,0.88);
    color: #fff;
    font-family: 'Inter', sans-serif;
    font-size: 7.5px;
    font-weight: 800;
    padding: 2px 4px;
    line-height: 1;
  }

  .bout-names {
    margin-top: 4px;
    font-size: 15.5px;
    font-weight: 800;
    text-transform: uppercase;
    letter-spacing: .02em;
    line-height: 1.02;
    color: var(--text-main);
    word-break: break-word;
    text-shadow: 0 1px 6px rgba(0,0,0,0.4);
  }
  .bout-names .x { color: var(--theme-accent); font-size: .78em; margin: 0 3px; font-weight: 800; font-style: italic; }
  .bout-div {
    margin-top: 1px;
    font-family: 'Barlow Condensed', sans-serif;
    font-size: 10px;
    font-weight: 700;
    text-transform: uppercase;
    color: var(--text-sub);
    letter-spacing: .06em;
  }
  .bout-div.title {
    color: #fde68a;
    background: rgba(180,83,9,.85);
    padding: 0 6px;
    border-radius: 3px;
    border: 1px solid rgba(251,191,36,.65);
    display: inline-block;
  }

  .band {
    background: #050507;
    color: #ffffff;
    text-align: center;
    padding: 5px 16px;
    margin: 6px 0;
    font-size: 16px;
    font-weight: 900;
    letter-spacing: .12em;
    text-transform: uppercase;
    border-top: 1px solid rgba(255,255,255,0.38);
    border-bottom: 1px solid rgba(255,255,255,0.38);
  }

  .footer-band {
    background: #050507;
    color: #ffffff;
    display: grid;
    grid-template-columns: 1fr auto 1fr;
    align-items: center;
    padding: 10px 20px;
    margin: 8px 0 0;
    border-top: 1px solid rgba(255,255,255,0.38);
  }
  .footer-meta-left {
    font-family: 'Inter', sans-serif;
    font-size: 9.5px;
    font-weight: 700;
    letter-spacing: .10em;
    text-transform: uppercase;
    color: #cbd5e1;
  }
  .footer-date { font-size: 25px; font-weight: 900; letter-spacing: .06em; text-transform: uppercase; text-align: center; color: #ffffff; }
  .footer-loc { font-family: 'Inter', sans-serif; font-size: 9.5px; font-weight: 700; color: #cbd5e1; letter-spacing: .08em; text-transform: uppercase; text-align: right; }
  .footer-loc span { display: block; color: var(--theme-accent); font-size: 8.5px; margin-top: 2px; }

  .rank-tag {
    position: absolute;
    top: 2px;
    left: 2px;
    background: rgba(5,5,7,0.88);
    color: var(--theme-accent);
    border: 1px solid var(--theme-accent);
    border-radius: 3px;
    padding: 0 3px;
    font-family: 'Inter', sans-serif;
    font-size: 8px;
    font-weight: 800;
    line-height: 1.3;
  }
  .fighter-slot.corner-b .rank-tag { left: auto; right: 2px; }
  .rank-tag.champ { background: #d4af37; color: #0b0b0e; border-color: #0b0b0e; }

  @media print {
    body { background: #fff; }
    .toolbar { display: none !important; }
    .sheet-wrap { padding: 0; }
    .poster { box-shadow: none; border: 0; max-width: none; }
  }
</style>
</head>
<body>
  <div class="toolbar">
    <div class="theme-picker">
      <span><strong>${lblPick}</strong></span>
      <button type="button" class="btn-random" onclick="randomizeTheme()">🎲 ${lblRandom}</button>
      ${POSTER_THEMES.map(
        (t) => `<button type="button" class="theme-dot ${t.id === initialTheme.id ? 'active' : ''}" data-theme="${t.id}" onclick="applyTheme('${t.id}')">
          <span class="swatch" style="background:${t.accent}"></span>${lang === 'en' ? t.labelEn : t.label}
        </button>`,
      ).join('')}
      <label class="custom-color">
        <span>${lang === 'en' ? 'Custom:' : 'Cor:'}</span>
        <input type="color" value="${initialTheme.accent}" oninput="applyCustomColor(this.value)" />
      </label>
      <label class="btn-upload">
        🖼️ ${lblUpload}
        <input type="file" accept="image/*" hidden onchange="uploadCustomBg(this)" />
      </label>
      <div id="userBgList" class="user-bg-list"></div>
    </div>
    <div class="toolbar-actions">
      <button class="btn-close" onclick="window.close()">${lblClose}</button>
      <button class="btn-print" onclick="window.print()">${lblPrint}</button>
    </div>
  </div>

  <div class="sheet-wrap">
    <div class="poster">
      <div class="poster-custom-bg" id="posterCustomBg"></div>
      <div class="poster-art" id="posterArt">${allArtworks[initialTheme.id]}</div>
      <div class="poster-inner">
        ${featured.length >= 2 ? `
        <header class="hero-3col">
          ${this.renderBout(featured[0], lang)}
          <div class="hero-center">
            <div class="center-shield">
              <div class="event-title">${this.esc(card.name)}</div>
              <div class="event-type-sub">${this.esc(eventTag)}</div>
            </div>
            <div class="hero-main-label">${lblMain}</div>
            <div class="hero-sub-meta">${this.esc(card.city || card.country || '')}</div>
          </div>
          ${this.renderBout(featured[1], lang)}
        </header>
        ` : `
        <header class="featured-single">
          <div class="hero-center" style="min-width:240px;">
            <div class="center-shield">
              <div class="event-title">${this.esc(card.name)}</div>
              <div class="event-type-sub">${this.esc(eventTag)}</div>
            </div>
            <div class="hero-main-label">${lblMain}</div>
          </div>
          ${featured.length === 1 ? this.renderBout(featured[0], lang) : ''}
        </header>
        `}

        ${this.renderSingleLineSection(mainRest, lang)}

        ${prelims.length ? `<div class="band">${lblPrelims}</div>${this.renderSingleLineSection(prelims, lang)}` : ''}
        ${early.length ? `<div class="band">${lblEarly}</div>${this.renderSingleLineSection(early, lang)}` : ''}

        <footer class="footer-band">
          <div class="footer-meta-left">${this.esc(eventTag)}</div>
          <div class="footer-date">${this.esc(dateBadge)}</div>
          <div class="footer-loc">
            ${this.esc(locationLine || 'LOCAL A DEFINIR')}
            <span>UFC ANALYTICS</span>
          </div>
        </footer>
      </div>
    </div>
  </div>

  <script>
    const THEMES = ${themesJson};
    const ARTWORKS = ${artworksJson};
    const STORAGE_BGS = 'ua-poster-user-bgs';
    const STORAGE_ACTIVE_BG = 'ua-poster-active-user-bg';
    let currentThemeId = '${initialTheme.id}';
    let activeUserBgId = null;

    function loadUserBgs() {
      try {
        return JSON.parse(localStorage.getItem(STORAGE_BGS) || '[]');
      } catch { return []; }
    }

    function saveUserBgs(list) {
      try {
        localStorage.setItem(STORAGE_BGS, JSON.stringify(list));
      } catch (e) {
        alert('${lang === 'en' ? 'Image too large for browser storage. Try a smaller image.' : 'Imagem muito grande para salvar no navegador. Use uma imagem menor.'}');
      }
    }

    function clearUserBgVisual() {
      activeUserBgId = null;
      localStorage.removeItem(STORAGE_ACTIVE_BG);
      const customEl = document.getElementById('posterCustomBg');
      const artEl = document.getElementById('posterArt');
      if (customEl) { customEl.style.display = 'none'; customEl.style.backgroundImage = ''; }
      if (artEl) artEl.style.display = 'block';
      renderUserBgList();
    }

    function applyUserBg(bg) {
      if (!bg) return;
      activeUserBgId = bg.id;
      localStorage.setItem(STORAGE_ACTIVE_BG, bg.id);
      const r = document.documentElement.style;
      r.setProperty('--poster-base', '#090a0f');
      r.setProperty('--text-main', '#ffffff');
      r.setProperty('--text-sub', '#e2e8f0');
      r.setProperty('--divider', 'rgba(255,255,255,0.28)');
      const customEl = document.getElementById('posterCustomBg');
      const artEl = document.getElementById('posterArt');
      if (customEl) {
        customEl.style.backgroundImage = 'url("' + bg.dataUrl + '")';
        customEl.style.display = 'block';
      }
      if (artEl) artEl.style.display = 'none';
      document.querySelectorAll('.theme-dot').forEach(b => b.classList.remove('active'));
      renderUserBgList();
    }

    function uploadCustomBg(input) {
      const file = input.files && input.files[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = function(ev) {
        const dataUrl = ev.target && ev.target.result;
        if (!dataUrl) return;
        const list = loadUserBgs();
        const item = {
          id: 'ubg-' + Date.now(),
          name: file.name.replace(/\.[^.]+$/, '').slice(0, 14) || 'Meu Fundo',
          dataUrl: dataUrl
        };
        list.unshift(item);
        if (list.length > 5) list.length = 5;
        saveUserBgs(list);
        applyUserBg(item);
      };
      reader.readAsDataURL(file);
      input.value = '';
    }

    function deleteUserBg(id, ev) {
      ev.stopPropagation();
      const list = loadUserBgs().filter(x => x.id !== id);
      saveUserBgs(list);
      if (activeUserBgId === id) {
        applyTheme(currentThemeId);
      } else {
        renderUserBgList();
      }
    }

    function renderUserBgList() {
      const host = document.getElementById('userBgList');
      if (!host) return;
      const list = loadUserBgs();
      host.innerHTML = list.map(bg =>
        '<span class="user-bg-chip ' + (bg.id === activeUserBgId ? 'active' : '') + '" onclick="selectUserBg(\\'' + bg.id + '\\')">' +
          '<img class="user-bg-thumb" src="' + bg.dataUrl + '" />' +
          '<span>' + bg.name.replace(/</g, '&lt;') + '</span>' +
          '<button type="button" class="user-bg-del" title="Remover" onclick="deleteUserBg(\\'' + bg.id + '\\', event)">×</button>' +
        '</span>'
      ).join('');
    }

    function selectUserBg(id) {
      const bg = loadUserBgs().find(x => x.id === id);
      if (bg) applyUserBg(bg);
    }

    function applyTheme(id) {
      const t = THEMES.find(x => x.id === id);
      if (!t) return;
      clearUserBgVisual();
      currentThemeId = id;
      const r = document.documentElement.style;
      r.setProperty('--theme-accent', t.accent);
      r.setProperty('--theme-secondary', t.secondary);
      r.setProperty('--poster-bg', t.bgGradient);
      r.setProperty('--poster-base', t.bgBase);
      r.setProperty('--text-main', t.textMain);
      r.setProperty('--text-sub', t.textSub);
      r.setProperty('--divider', t.divider);
      const artEl = document.getElementById('posterArt');
      if (artEl && ARTWORKS[id]) artEl.innerHTML = ARTWORKS[id];
      document.querySelectorAll('.theme-dot').forEach(b => b.classList.toggle('active', b.dataset.theme === id));
    }

    function randomizeTheme() {
      const others = THEMES.filter(x => x.id !== currentThemeId);
      const pick = others[Math.floor(Math.random() * others.length)] || THEMES[0];
      applyTheme(pick.id);
    }

    function applyCustomColor(hex) {
      clearUserBgVisual();
      const r = document.documentElement.style;
      r.setProperty('--theme-accent', hex);
      r.setProperty('--theme-secondary', hex);
      r.setProperty('--poster-bg', 'radial-gradient(circle at 50% 8%, ' + hex + '3a, transparent 55%), radial-gradient(circle at 85% 90%, ' + hex + '22, transparent 48%), linear-gradient(180deg, #0b0d13 0%, #12151f 55%, #08090e 100%)');
      r.setProperty('--poster-base', '#0b0d13');
      r.setProperty('--text-main', '#f8fafc');
      r.setProperty('--text-sub', '#cbd5e1');
      r.setProperty('--divider', hex + '44');
      document.querySelectorAll('.theme-dot').forEach(b => b.classList.remove('active'));
    }

    (function initUserBgs() {
      renderUserBgList();
      const activeId = localStorage.getItem(STORAGE_ACTIVE_BG);
      if (activeId) {
        const bg = loadUserBgs().find(x => x.id === activeId);
        if (bg) applyUserBg(bg);
      }
    })();
  </script>
</body>
</html>`;
  }

  private renderDesignerArtwork(theme: PosterTheme, cardName: string): string {
    const wm = this.esc((cardName || 'UFC').toUpperCase());
    const oct = (cx: number, cy: number, r: number): string => {
      const pts: string[] = [];
      for (let i = 0; i < 8; i++) {
        const a = (Math.PI / 8) + (i * Math.PI) / 4;
        pts.push(`${(cx + r * Math.cos(a)).toFixed(1)},${(cy + r * Math.sin(a)).toFixed(1)}`);
      }
      return pts.join(' ');
    };

    switch (theme.artStyle) {
      case 'fn-arena-perspective':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <radialGradient id="top-pink" cx="50%" cy="6%" r="55%">
              <stop offset="0%" stop-color="#f472b6" stop-opacity="0.48"/>
              <stop offset="45%" stop-color="#6366f1" stop-opacity="0.20"/>
              <stop offset="100%" stop-color="#0f172a" stop-opacity="0"/>
            </radialGradient>
            <linearGradient id="red-haze" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0%" stop-color="#dc2626" stop-opacity="0.32"/>
              <stop offset="100%" stop-color="#dc2626" stop-opacity="0"/>
            </linearGradient>
          </defs>
          <rect width="800" height="1120" fill="url(#top-pink)"/>
          <polygon points="0,240 480,360 360,640 0,560" fill="url(#red-haze)"/>
          <g stroke="#ffffff" stroke-opacity="0.09" stroke-width="1">
            <line x1="400" y1="210" x2="0" y2="0"/><line x1="400" y1="210" x2="200" y2="0"/>
            <line x1="400" y1="210" x2="600" y2="0"/><line x1="400" y1="210" x2="800" y2="0"/>
            <line x1="400" y1="210" x2="0" y2="380"/><line x1="400" y1="210" x2="800" y2="380"/>
            <line x1="400" y1="210" x2="0" y2="760"/><line x1="400" y1="210" x2="800" y2="760"/>
            <line x1="400" y1="210" x2="120" y2="1120"/><line x1="400" y1="210" x2="680" y2="1120"/>
          </g>
          <path d="M520,1120 L740,720 L800,720 L800,1120 Z" fill="#000000" fill-opacity="0.35"/>
        </svg>`;

      case 'fn-skyline-gold':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <radialGradient id="sky-glow" cx="50%" cy="34%" r="42%">
              <stop offset="0%" stop-color="#f59e0b" stop-opacity="0.38"/>
              <stop offset="60%" stop-color="#92400e" stop-opacity="0.16"/>
              <stop offset="100%" stop-color="#050507" stop-opacity="0"/>
            </radialGradient>
          </defs>
          <rect width="800" height="1120" fill="url(#sky-glow)"/>
          <g fill="#f59e0b" fill-opacity="0.14">
            <rect x="235" y="255" width="32" height="165"/>
            <rect x="274" y="220" width="38" height="200"/>
            <rect x="319" y="270" width="26" height="150"/>
            <rect x="352" y="238" width="44" height="182"/>
            <rect x="403" y="232" width="46" height="188"/>
            <rect x="456" y="265" width="30" height="155"/>
            <rect x="494" y="218" width="40" height="202"/>
            <rect x="541" y="258" width="28" height="162"/>
          </g>
          <rect x="210" y="420" width="380" height="580" fill="#1c150c" fill-opacity="0.36"/>
          <line x1="210" y1="420" x2="590" y2="420" stroke="#fbbf24" stroke-opacity="0.28" stroke-width="1.5"/>
        </svg>`;

      case 'ufc-331-pop':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <text x="400" y="340" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="235" font-weight="900" fill="#ffffff" fill-opacity="0.14" letter-spacing="4">${wm}</text>
          <text x="400" y="545" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="235" font-weight="900" fill="#ffffff" fill-opacity="0.11" letter-spacing="4">${wm}</text>
          <text x="400" y="750" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="235" font-weight="900" fill="#ffffff" fill-opacity="0.11" letter-spacing="4">${wm}</text>
          <text x="400" y="955" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="235" font-weight="900" fill="#ffffff" fill-opacity="0.12" letter-spacing="4">${wm}</text>
        </svg>`;

      case 'ufc-316-ember':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <radialGradient id="ember-l" cx="5%" cy="32%" r="35%">
              <stop offset="0%" stop-color="#ef4444" stop-opacity="0.45"/>
              <stop offset="100%" stop-color="#ef4444" stop-opacity="0"/>
            </radialGradient>
            <radialGradient id="ember-r" cx="95%" cy="36%" r="35%">
              <stop offset="0%" stop-color="#ef4444" stop-opacity="0.45"/>
              <stop offset="100%" stop-color="#ef4444" stop-opacity="0"/>
            </radialGradient>
            <radialGradient id="ember-b" cx="50%" cy="88%" r="48%">
              <stop offset="0%" stop-color="#b91c1c" stop-opacity="0.32"/>
              <stop offset="100%" stop-color="#000000" stop-opacity="0"/>
            </radialGradient>
          </defs>
          <rect width="800" height="1120" fill="url(#ember-l)"/>
          <rect width="800" height="1120" fill="url(#ember-r)"/>
          <rect width="800" height="1120" fill="url(#ember-b)"/>
          <g fill="#fca5a5" fill-opacity="0.35">
            <circle cx="52" cy="180" r="1.8"/><circle cx="88" cy="240" r="1.2"/><circle cx="38" cy="340" r="2.1"/>
            <circle cx="745" cy="210" r="1.8"/><circle cx="712" cy="295" r="1.3"/><circle cx="764" cy="410" r="2.0"/>
            <circle cx="64" cy="790" r="1.6"/><circle cx="732" cy="830" r="1.8"/><circle cx="110" cy="910" r="1.3"/>
          </g>
        </svg>`;

      case 'octagon-gold':
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <polygon points="${oct(400, 250, 220)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.24" stroke-width="2.5"/>
          <polygon points="${oct(400, 250, 180)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.14" stroke-width="1.2" stroke-dasharray="8 6"/>
          <polygon points="${oct(400, 760, 310)}" fill="none" stroke="var(--theme-secondary)" stroke-opacity="0.10" stroke-width="2"/>
          <text x="400" y="305" text-anchor="middle" font-family="Barlow Condensed, Impact, sans-serif" font-size="140" font-weight="900" font-style="italic" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.11" stroke-width="2">${wm}</text>
        </svg>`;

      case 'brazil-kinetic':
      default:
        return `<svg viewBox="0 0 800 1120" preserveAspectRatio="none" xmlns="http://www.w3.org/2000/svg">
          <polygon points="-40,140 135,0 185,0 -40,240" fill="var(--theme-accent)" fill-opacity="0.22"/>
          <polygon points="-40,260 220,0 242,0 -40,300" fill="var(--theme-secondary)" fill-opacity="0.26"/>
          <polygon points="840,780 610,1120 675,1120 840,860" fill="var(--theme-accent)" fill-opacity="0.22"/>
          <polygon points="840,890 695,1120 725,1120 840,940" fill="var(--theme-secondary)" fill-opacity="0.28"/>
          <polygon points="${oct(400, 250, 210)}" fill="none" stroke="var(--theme-accent)" stroke-opacity="0.16" stroke-width="2"/>
        </svg>`;
    }
  }

  private renderSingleLineSection(fights: PosterFight[], lang: 'pt' | 'en'): string {
    if (!fights.length) return '';
    const count = fights.length;
    const sizeClass = count >= 6 ? 'cols-6' : `cols-${count}`;
    return `<div class="adaptive-row ${sizeClass}" style="grid-template-columns: repeat(${count}, minmax(0, 1fr));">
      ${fights.map((f) => this.renderBout(f, lang)).join('')}
    </div>`;
  }

  private renderBout(f: PosterFight, lang: 'pt' | 'en'): string {
    const aPhoto = this.resolveImg(f.fighterA?.photoUrl);
    const bPhoto = this.resolveImg(f.fighterB?.photoUrl);
    const aLast = this.lastName(f.fighterA?.name);
    const bLast = this.lastName(f.fighterB?.name);
    const divText = f.titleFight
      ? (lang === 'en'
          ? (f.interimTitle ? `INTERIM TITLE · ${f.division || ''}` : `TITLE BOUT · ${f.division || ''}`)
          : (f.interimTitle ? `CINTURÃO INTERINO · ${f.division || ''}` : `PELO CINTURÃO · ${f.division || ''}`))
      : (f.division || (lang === 'en' ? 'CATCHWEIGHT' : 'PESO COMBINADO'));

    return `<div class="bout-card">
      <div class="photos">
        <div class="fighter-slot corner-a">
          <img src="${aPhoto}" alt="${this.esc(f.fighterA?.name || '')}" />
          ${this.renderRankBadge(f.fighterA)}
          ${this.renderFlag(f.fighterA?.nationality)}
        </div>
        <div class="fighter-slot corner-b">
          <img src="${bPhoto}" alt="${this.esc(f.fighterB?.name || '')}" />
          ${this.renderRankBadge(f.fighterB)}
          ${this.renderFlag(f.fighterB?.nationality)}
        </div>
      </div>
      <div class="bout-names">${this.esc(aLast)}<span class="x">x</span>${this.esc(bLast)}</div>
      <div class="bout-div ${f.titleFight ? 'title' : ''}">${this.esc(divText)}</div>
    </div>`;
  }

  private renderRankBadge(fighter: PosterFighter | undefined): string {
    if (!fighter) return '';
    if (fighter.champion) return `<span class="rank-tag champ">C</span>`;
    const candidates = [fighter.mediaRank, fighter.metaRank].filter((r): r is number => r != null && r > 0);
    if (!candidates.length) return '';
    const best = Math.min(...candidates);
    return `<span class="rank-tag">#${best}</span>`;
  }

  private renderFlag(nat?: string): string {
    const info = this.flags.resolve(nat);
    if (info.flagUrl) {
      return `<div class="flag-pill"><img src="${info.flagUrl}" alt="${info.code}" /></div>`;
    }
    return `<div class="flag-pill"><span class="flag-code">${info.code}</span></div>`;
  }

  private resolveImg(url?: string): string {
    const origin = window.location.origin;
    if (!url || url.includes('placeholder')) return `${origin}/athlete-placeholder.svg`;
    if (url.startsWith('/')) return `http://localhost:8080${url}`;
    return url;
  }

  private lastName(full?: string): string {
    if (!full) return 'TBD';
    const parts = full.trim().split(/\s+/);
    return parts.length > 1 ? parts[parts.length - 1] : parts[0];
  }

  private formatPosterDate(iso: string | undefined, lang: 'pt' | 'en'): string {
    if (!iso) return lang === 'en' ? 'DATE TBD' : 'DATA A DEFINIR';
    const d = new Date(iso + 'T12:00:00');
    if (isNaN(d.getTime())) return iso;
    const months = lang === 'en'
      ? ['JAN', 'FEB', 'MAR', 'APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC']
      : ['JAN', 'FEV', 'MAR', 'ABR', 'MAI', 'JUN', 'JUL', 'AGO', 'SET', 'OUT', 'NOV', 'DEZ'];
    const days = lang === 'en'
      ? ['SUN', 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT']
      : ['DOM', 'SEG', 'TER', 'QUA', 'QUI', 'SEX', 'SÁB'];
    return `${String(d.getDate()).padStart(2, '0')} ${months[d.getMonth()]} · ${days[d.getDay()]}`;
  }

  private boutRank(b: string): number {
    const order: Record<string, number> = {
      MAIN_EVENT: 0,
      CO_MAIN_EVENT: 1,
      MAIN_CARD: 2,
      PRELIMS: 3,
      EARLY_PRELIMS: 4,
    };
    return order[b] ?? 5;
  }

  private esc(s: string): string {
    return (s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }
}
