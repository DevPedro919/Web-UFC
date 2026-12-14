import { Injectable } from '@angular/core';

export interface CountryFlagInfo {
  iso2: string | null;
  code: string;
  flagUrl: string | null;
}

const UFC_COUNTRY_ALIASES: Record<string, string> = {
  usa: 'us',
  'u.s.a.': 'us',
  'united states': 'us',
  'united states of america': 'us',
  'estados unidos': 'us',
  american: 'us',
  brasil: 'br',
  brazil: 'br',
  brazilian: 'br',
  england: 'gb-eng',
  inglaterra: 'gb-eng',
  english: 'gb-eng',
  scotland: 'gb-sct',
  escocia: 'gb-sct',
  scottish: 'gb-sct',
  wales: 'gb-wls',
  'pais de gales': 'gb-wls',
  welsh: 'gb-wls',
  'northern ireland': 'gb-nir',
  'irlanda do norte': 'gb-nir',
  uk: 'gb',
  'u.k.': 'gb',
  'united kingdom': 'gb',
  'reino unido': 'gb',
  'great britain': 'gb',
  british: 'gb',
  russia: 'ru',
  russian: 'ru',
  'russian federation': 'ru',
  dagestan: 'ru',
  chechnya: 'ru',
  'south korea': 'kr',
  'korea republic': 'kr',
  'republic of korea': 'kr',
  korea: 'kr',
  'coreia do sul': 'kr',
  'north korea': 'kp',
  'czech republic': 'cz',
  czechia: 'cz',
  'republica tcheca': 'cz',
  chequia: 'cz',
  uae: 'ae',
  'united arab emirates': 'ae',
  'emirados arabes unidos': 'ae',
  'emirados arabes': 'ae',
  turkey: 'tr',
  turkiye: 'tr',
  turquia: 'tr',
  'ivory coast': 'ci',
  "cote d'ivoire": 'ci',
  'costa do marfim': 'ci',
  'dr congo': 'cd',
  'democratic republic of the congo': 'cd',
  congo: 'cg',
  'republic of the congo': 'cg',
  myanmar: 'mm',
  burma: 'mm',
  birmania: 'mm',
  taiwan: 'tw',
  'chinese taipei': 'tw',
  'hong kong': 'hk',
  macau: 'mo',
  palestine: 'ps',
  palestina: 'ps',
  kosovo: 'xk',
  bosnia: 'ba',
  'bosnia and herzegovina': 'ba',
  'bosnia e herzegovina': 'ba',
  'trinidad and tobago': 'tt',
  'trinidad e tobago': 'tt',
  'cape verde': 'cv',
  'cabo verde': 'cv',
  'north macedonia': 'mk',
  macedonia: 'mk',
  'macedonia do norte': 'mk',
  moldova: 'md',
  moldavia: 'md',
  'samoa americana': 'as',
  'american samoa': 'as',
  france: 'fr',
  franca: 'fr',
  french: 'fr',
  holland: 'nl',
  holanda: 'nl',
  netherlands: 'nl',
  'paises baixos': 'nl',
  dutch: 'nl',
  'new zealand': 'nz',
  'nova zelandia': 'nz',
  'south africa': 'za',
  'africa do sul': 'za',
  iran: 'ir',
  ira: 'ir',
  syria: 'sy',
  siria: 'sy',
  vietnam: 'vn',
  vietna: 'vn',
  laos: 'la',
  brunei: 'bn',
  'east timor': 'tl',
  'timor leste': 'tl',
  'timor-leste': 'tl',
  eswatini: 'sz',
  swaziland: 'sz',
  caucasus: 'ru',
};

@Injectable({ providedIn: 'root' })
export class CountryFlagService {
  private readonly nameToIso = new Map<string, string>();

  constructor() {
    this.buildIsoIndex();
  }

  resolve(nationality?: string | null): CountryFlagInfo {
    if (!nationality || !nationality.trim()) {
      return { iso2: null, code: 'UFC', flagUrl: null };
    }

    const raw = nationality.trim();
    const norm = this.normalize(raw);

    // Direct 2-letter ISO code input (e.g. "BR", "US")
    if (/^[a-z]{2}$/.test(norm) && this.isKnownIso(norm)) {
      return this.makeInfo(norm, raw);
    }

    // Alias lookup (exact or comma/parenthesis-split)
    const directAlias = UFC_COUNTRY_ALIASES[norm];
    if (directAlias) {
      return this.makeInfo(directAlias, raw);
    }

    // Intl.DisplayNames exact match (all world countries in EN and PT)
    const exactIso = this.nameToIso.get(norm);
    if (exactIso) {
      return this.makeInfo(exactIso, raw);
    }

    // Try parts if string contains comma, slash, or parentheses (e.g. "Rio de Janeiro, Brazil")
    const parts = raw.split(/[,/()]+/).map((p) => this.normalize(p)).filter(Boolean);
    for (let i = parts.length - 1; i >= 0; i--) {
      const part = parts[i];
      const aliasHit = UFC_COUNTRY_ALIASES[part] || this.nameToIso.get(part);
      if (aliasHit) {
        return this.makeInfo(aliasHit, raw);
      }
    }

    // Substring match against aliases & country names
    for (const [key, iso] of Object.entries(UFC_COUNTRY_ALIASES)) {
      if (key.length >= 4 && norm.includes(key)) {
        return this.makeInfo(iso, raw);
      }
    }
    for (const [name, iso] of this.nameToIso.entries()) {
      if (name.length >= 4 && norm.includes(name)) {
        return this.makeInfo(iso, raw);
      }
    }

    return {
      iso2: null,
      code: raw.slice(0, 3).toUpperCase(),
      flagUrl: null,
    };
  }

  private makeInfo(iso2: string, raw: string): CountryFlagInfo {
    const cleanIso = iso2.toLowerCase();
    const shortCode = cleanIso.startsWith('gb-')
      ? cleanIso.slice(3).toUpperCase()
      : cleanIso.toUpperCase();
    return {
      iso2: cleanIso,
      code: shortCode || raw.slice(0, 3).toUpperCase(),
      flagUrl: `https://flagcdn.com/w40/${cleanIso}.png`,
    };
  }

  private buildIsoIndex(): void {
    const letters = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ';
    const locales = ['en', 'pt'];
    for (const locale of locales) {
      let dn: Intl.DisplayNames | null = null;
      try {
        dn = new Intl.DisplayNames([locale], { type: 'region' });
      } catch {
        dn = null;
      }
      if (!dn) continue;

      for (let i = 0; i < letters.length; i++) {
        for (let j = 0; j < letters.length; j++) {
          const code = letters[i] + letters[j];
          // Skip user-assigned / macro / non-country codes
          if (code === 'EU' || code === 'UN' || code === 'EZ' || code === 'XA' || code === 'XB') continue;
          const label = dn.of(code);
          if (label && label.toUpperCase() !== code) {
            this.nameToIso.set(this.normalize(label), code.toLowerCase());
          }
        }
      }
    }
  }

  private isKnownIso(code2: string): boolean {
    for (const iso of this.nameToIso.values()) {
      if (iso === code2) return true;
    }
    return false;
  }

  private normalize(value: string): string {
    return value
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase()
      .replace(/\s+/g, ' ')
      .trim();
  }
}
