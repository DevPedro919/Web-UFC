import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Athlete, UfcApiService } from '../../core/services/ufc-api.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';

@Component({
  selector: 'app-wishlist-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './wishlist.page.html',
  styleUrl: './wishlist.page.scss',
})
export class WishlistPage implements OnInit {
  private api = inject(UfcApiService);
  private photos = inject(FighterPhotoService);

  items = signal<any[]>([]);
  loading = signal(true);
  error = signal('');
  filter = signal<'TODAS' | 'SONHO' | 'ANUNCIADA' | 'ACONTECEU'>('TODAS');

  searchA = signal('');
  searchB = signal('');
  resultsA = signal<Athlete[]>([]);
  resultsB = signal<Athlete[]>([]);
  pickedA = signal<Athlete | null>(null);
  pickedB = signal<Athlete | null>(null);
  hype = signal(5);
  note = signal('');
  private timers: Record<string, any> = {};

  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading.set(true);
    this.api.wishlist().subscribe({
      next: (r: any) => {
        const list = r?.data || [];
        this.items.set(list);
        this.loading.set(false);
        this.photos.resolveMissing(list.flatMap((w: any) => [{ name: w.fighterAName }, { name: w.fighterBName }]));
      },
      error: () => { this.error.set('Não consegui carregar (backend rodando?).'); this.loading.set(false); },
    });
  }

  visible(): any[] {
    const f = this.filter();
    return f === 'TODAS' ? this.items() : this.items().filter((w) => w.status === f);
  }

  onSearch(side: 'A' | 'B', q: string): void {
    if (side === 'A') { this.searchA.set(q); this.pickedA.set(null); }
    else { this.searchB.set(q); this.pickedB.set(null); }
    clearTimeout(this.timers[side]);
    if (q.trim().length < 2) { (side === 'A' ? this.resultsA : this.resultsB).set([]); return; }
    this.timers[side] = setTimeout(() => {
      this.api.athletes({ q: q.trim(), size: 8, status: 'ACTIVE', sort: 'rankingPosition' }).subscribe({
        next: (r: any) => {
          const list = r?.data || [];
          (side === 'A' ? this.resultsA : this.resultsB).set(list);
          this.photos.resolveMissing(list);
        },
        error: () => (side === 'A' ? this.resultsA : this.resultsB).set([]),
      });
    }, 300);
  }

  pick(side: 'A' | 'B', a: Athlete): void {
    if (side === 'A') { this.pickedA.set(a); this.searchA.set(a.name); this.resultsA.set([]); }
    else { this.pickedB.set(a); this.searchB.set(a.name); this.resultsB.set([]); }
  }

  add(): void {
    const a = this.pickedA(), b = this.pickedB();
    if (!a || !b || a.publicId === b.publicId) { this.error.set('Escolhe dois lutadores diferentes nas buscas.'); return; }
    this.error.set('');
    this.api.addWishlist({
      fighterAPublicId: a.publicId, fighterAName: a.name,
      fighterBPublicId: b.publicId, fighterBName: b.name,
      division: a.division || b.division || null, hype: this.hype(), status: 'SONHO', note: this.note() || null,
    }).subscribe({
      next: () => { this.pickedA.set(null); this.pickedB.set(null); this.searchA.set(''); this.searchB.set(''); this.note.set(''); this.load(); },
      error: () => this.error.set('Erro ao adicionar.'),
    });
  }

  setStatus(w: any, status: string): void {
    this.api.updateWishlist(w.publicId, { ...w, status }).subscribe({ next: () => this.load() });
  }
  setHype(w: any, hype: number): void {
    this.api.updateWishlist(w.publicId, { ...w, hype }).subscribe({ next: () => this.load() });
  }
  remove(w: any): void {
    this.api.deleteWishlist(w.publicId).subscribe({ next: () => this.load() });
  }

  photo(name?: string, url?: string | null): string { return this.photos.photo(url, name); }
  onImgError(ev: Event): void { this.photos.onImgError(ev); }
  flames(h: number): string { return '🔥'.repeat(Math.max(1, Math.min(5, h || 3))); }
  statusLabel(s: string): string {
    return s === 'ANUNCIADA' ? '📣 Anunciada!' : s === 'ACONTECEU' ? '✅ Aconteceu' : '💭 Sonho';
  }
}
