import { Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';

export interface FavoriteFighter {
  athletePublicId: string;
  name: string;
  nickname?: string;
  nationality?: string;
  division?: string;
  status?: string;
  champion: boolean;
  rankingPosition?: number;
  wins?: number;
  losses?: number;
  draws?: number;
  photoUrl?: string;
  lastUfcFight?: string;
  nextFightEvent?: string;
  nextFightDate?: string;
  nextOpponent?: string;
  priority: number;
  note?: string;
  notify: boolean;
}

/** Single source of truth for favorites across the app (star buttons, page, filters). */
@Injectable({ providedIn: 'root' })
export class FavoritesService {
  private readonly base = 'http://localhost:8080/api/v1/favorites';
  readonly favorites = signal<FavoriteFighter[]>([]);
  readonly ids = signal<Set<string>>(new Set());
  private loaded = false;

  constructor(private http: HttpClient) {}

  load(force = false): void {
    if (this.loaded && !force) return;
    this.loaded = true;
    this.http.get<any>(this.base).subscribe({
      next: (r) => this.setAll(r?.data || []),
      error: () => { this.loaded = false; },
    });
  }

  isFavorite(publicId: string | null | undefined): boolean {
    return !!publicId && this.ids().has(publicId);
  }

  toggle(publicId: string): void {
    // Optimistic: flip now, reconcile with the server answer.
    const was = this.isFavorite(publicId);
    const next = new Set(this.ids());
    if (was) next.delete(publicId); else next.add(publicId);
    this.ids.set(next);
    this.http.post<any>(`${this.base}/${publicId}/toggle`, {}).subscribe({
      next: () => this.load(true),
      error: () => this.load(true),
    });
  }

  update(publicId: string, patch: Partial<Pick<FavoriteFighter, 'note' | 'notify' | 'priority'>>): void {
    this.http.put<any>(`${this.base}/${publicId}`, patch).subscribe({ next: () => this.load(true) });
  }

  private setAll(list: FavoriteFighter[]): void {
    this.favorites.set(list);
    this.ids.set(new Set(list.map((f) => f.athletePublicId)));
  }
}
