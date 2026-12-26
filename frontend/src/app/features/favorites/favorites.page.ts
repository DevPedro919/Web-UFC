import { Component, OnInit, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FavoritesService, FavoriteFighter } from '../../core/services/favorites.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';
import { Athlete, UfcApiService } from '../../core/services/ufc-api.service';

@Component({
  selector: 'app-favorites-page',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './favorites.page.html',
  styleUrl: './favorites.page.scss',
})
export class FavoritesPage implements OnInit {
  filter = signal<'ALL' | 'UPCOMING' | 'CHAMPIONS'>('ALL');
  query = signal('');
  results = signal<Athlete[]>([]);
  searching = signal(false);
  private searchTimer: any = null;
  editingNote = signal<string | null>(null);
  noteDraft = signal('');

  visible = computed(() => {
    const list = this.fav.favorites();
    switch (this.filter()) {
      case 'UPCOMING': return list.filter((f) => f.nextFightDate);
      case 'CHAMPIONS': return list.filter((f) => f.champion || f.rankingPosition);
      default: return list;
    }
  });

  constructor(public fav: FavoritesService, private photos: FighterPhotoService, private api: UfcApiService) {}

  ngOnInit(): void { this.fav.load(true); }

  onQuery(q: string): void {
    this.query.set(q);
    clearTimeout(this.searchTimer);
    if (q.trim().length < 2) { this.results.set([]); this.searching.set(false); return; }
    this.searching.set(true);
    this.searchTimer = setTimeout(() => {
      this.api.athletes({ q: q.trim(), size: 12, sort: 'rankingPosition', dir: 'asc' }).subscribe({
        next: (r: any) => { const list = r?.data || []; this.results.set(list); this.photos.resolveMissing(list); this.searching.set(false); },
        error: () => { this.results.set([]); this.searching.set(false); },
      });
    }, 300);
  }

  clearSearch(): void { this.query.set(''); this.results.set([]); }

  athletePhoto(a: Athlete): string { return this.photos.photo((a as any).photoUrl, a.name); }

  photo(f: FavoriteFighter): string { return this.photos.photo(f.photoUrl, f.name); }
  onImgError(e: Event): void { this.photos.onImgError(e); }

  record(f: FavoriteFighter): string {
    return `${f.wins ?? 0}-${f.losses ?? 0}${f.draws ? '-' + f.draws : ''}`;
  }

  statusLabel(f: FavoriteFighter): string {
    switch (f.status) {
      case 'ACTIVE': return 'Ativo';
      case 'RELEASED': return 'Demitido / Não contratado';
      case 'INACTIVE': return 'Inativo';
      case 'RETIRED': return 'Aposentado';
      default: return f.status || '-';
    }
  }

  startNote(f: FavoriteFighter): void {
    this.editingNote.set(f.athletePublicId);
    this.noteDraft.set(f.note || '');
  }

  saveNote(f: FavoriteFighter): void {
    this.fav.update(f.athletePublicId, { note: this.noteDraft() });
    this.editingNote.set(null);
  }
}
