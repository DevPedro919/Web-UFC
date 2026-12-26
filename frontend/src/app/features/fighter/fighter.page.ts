import { Component, OnInit, inject, signal } from '@angular/core';
import { label } from '../../core/labels';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';
import { FavoritesService } from '../../core/services/favorites.service';

@Component({
  selector: 'app-fighter-page',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './fighter.page.html',
  styleUrl: './fighter.page.scss',
})
export class FighterPage implements OnInit {
  private api = inject(UfcApiService);
  private photos = inject(FighterPhotoService);
  private route = inject(ActivatedRoute);
  favorites = inject(FavoritesService);

  athlete = signal<any>(null);
  fights = signal<any[]>([]);
  valences = signal<any[]>([]);
  loading = signal(true);
  error = signal('');

  ngOnInit(): void {
    this.favorites.load();
    this.route.paramMap.subscribe((params) => {
      const id = params.get('publicId');
      if (id) this.load(id);
    });
  }

  private load(id: string): void {
    this.loading.set(true);
    this.error.set('');
    this.api.athleteProfile(id).subscribe({
      next: (r: any) => { this.athlete.set(r?.data?.athlete || r?.data || null); this.loading.set(false); },
      error: () => {
        this.api.athlete(id).subscribe({
          next: (r: any) => { this.athlete.set(r?.data || null); this.loading.set(false); },
          error: () => { this.error.set('Lutador não encontrado.'); this.loading.set(false); },
        });
      },
    });
    this.api.fights(id, { size: 60 }).subscribe({
      next: (r: any) => this.fights.set((r?.data || []).slice().sort((x: any, y: any) =>
        String(y.eventDate || y.date || '').localeCompare(String(x.eventDate || x.date || '')))),
      error: () => this.fights.set([]),
    });
    this.api.valences(id).subscribe({
      next: (r: any) => {
        const d = r?.data;
        const list = Array.isArray(d) ? d : d ? Object.entries(d).map(([label, value]) => ({ label, value })) : [];
        this.valences.set(list.filter((v: any) => typeof (v.value ?? v.score) === 'number'));
      },
      error: () => this.valences.set([]),
    });
  }

  photo(): string {
    const a = this.athlete();
    return this.photos.photo(a?.photoUrl, a?.name);
  }
  onImgError(ev: Event): void { this.photos.onImgError(ev); }

  recordText(): string {
    const r = this.athlete()?.record || {};
    return `${r.wins ?? 0}-${r.losses ?? 0}-${r.draws ?? 0}${r.noContests ? ' (' + r.noContests + ' NC)' : ''}`;
  }
  statusLabel(): string {
    const map: Record<string, string> = { ACTIVE: 'Ativo no UFC', RELEASED: 'Demitido / Não contratado', INACTIVE: 'Inativo', RETIRED: 'Aposentado' };
    return map[this.athlete()?.status] || this.athlete()?.status || '-';
  }
  resultClass(f: any): string {
    const r = String(f.result || f.outcome || '').toUpperCase();
    return r.startsWith('W') || r === 'WIN' ? 'win' : r.startsWith('L') ? 'loss' : 'draw';
  }
  resultLabel(f: any): string {
    const c = this.resultClass(f);
    return c === 'win' ? 'V' : c === 'loss' ? 'D' : 'E';
  }
  valenceValue(v: any): number { return Math.round(v.value ?? v.score ?? 0); }
  toggleFavorite(): void {
    const a = this.athlete();
    if (a?.publicId) this.favorites.toggle(a.publicId);
  }
  methodLabel(m?: string | null): string { return label(m); }
}

// (label helper re-exported for template use via methodLabel)
