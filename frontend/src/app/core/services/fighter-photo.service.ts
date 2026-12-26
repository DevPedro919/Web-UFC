import { Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';

/**
 * System-wide fighter photo resolution.
 *
 * Screens receive photoUrl from the API, but some fighters still arrive
 * without a photo (or with the placeholder). For those, this service looks
 * up the front-facing ESPN headshot by exact (accent-insensitive) name
 * match and caches the result, so every screen shows the same photo.
 * A different fighter is never guessed: no exact match keeps the placeholder.
 */
@Injectable({ providedIn: 'root' })
export class FighterPhotoService {
  readonly placeholder = '/athlete-placeholder.svg';

  private readonly resolved = signal<Record<string, string>>({});
  private readonly pending = new Set<string>();
  private cacheLoaded = false;

  constructor(private http: HttpClient) {}

  isMissing(url?: string | null): boolean {
    return !url || !url.trim() || url.includes('placeholder');
  }

  /** Best photo for a fighter: API photo, else cached ESPN headshot, else placeholder. */
  photo(url?: string | null, name?: string | null): string {
    if (!this.isMissing(url)) {
      const clean = (url as string).trim();
      return clean.startsWith('/') ? `http://localhost:8080${clean}` : clean;
    }
    const cached = name ? this.cachedPhoto(name) : '';
    return cached || this.placeholder;
  }

  cachedPhoto(name: string): string {
    this.loadCache();
    return this.resolved()[this.normalizeName(name)] || '';
  }

  /** Resolve ESPN headshots for every fighter in the list who has no photo yet. */
  resolveMissing(fighters: Array<{ name?: string | null; photoUrl?: string | null }>): void {
    this.loadCache();
    const names = new Set<string>();
    for (const f of fighters || []) {
      if (f?.name && this.isMissing(f.photoUrl)) names.add(f.name);
    }
    [...names]
      .filter((name) => !this.cachedPhoto(name) && !this.pending.has(this.normalizeName(name)))
      .forEach((name, i) => setTimeout(() => this.fetchEspnPhoto(name), i * 60));
  }

  onImgError(ev: Event): void {
    const img = ev.target as HTMLImageElement;
    if (img && !img.src.endsWith(this.placeholder)) img.src = this.placeholder;
  }

  normalizeName(name: string): string {
    return (name || '')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase()
      .replace(/[^a-z0-9 ]/g, ' ')
      .replace(/\s+/g, ' ')
      .trim();
  }

  private loadCache(): void {
    if (this.cacheLoaded) return;
    this.cacheLoaded = true;
    try {
      const raw = localStorage.getItem('ufc.espnPhotos.v1');
      if (raw) this.resolved.set(JSON.parse(raw) || {});
    } catch {
      /* cache is optional */
    }
  }

  private fetchEspnPhoto(name: string): void {
    const key = this.normalizeName(name);
    if (!key || this.pending.has(key) || this.cachedPhoto(name)) return;
    this.pending.add(key);
    const url = `https://site.web.api.espn.com/apis/common/v3/search?query=${encodeURIComponent(name)}&limit=5&type=player`;
    this.http.get<any>(url).subscribe({
      next: (res: any) => {
        const items = (res?.items || []) as any[];
        const match = items.find(
          (item) => item?.sport === 'mma' && this.normalizeName(item?.displayName || '') === key,
        );
        const href =
          match?.headshot?.href ||
          (match?.id ? `https://a.espncdn.com/i/headshots/mma/players/full/${match.id}.png` : '');
        if (href) {
          const next = { ...this.resolved(), [key]: href };
          this.resolved.set(next);
          try {
            localStorage.setItem('ufc.espnPhotos.v1', JSON.stringify(next));
          } catch {
            /* cache is optional */
          }
        }
      },
      error: () => {
        /* keep placeholder when the ESPN lookup fails */
      },
    });
  }
}
