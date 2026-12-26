import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';

@Component({
  selector: 'app-belts-page',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './belts.page.html',
  styleUrl: './belts.page.scss',
})
export class BeltsPage implements OnInit {
  private api = inject(UfcApiService);
  private photos = inject(FighterPhotoService);

  divisions = signal<string[]>([]);
  reignsByDivision = signal<Record<string, any[]>>({});
  selected = signal('');
  loading = signal(true);
  error = signal('');

  ngOnInit(): void {
    this.api.beltTimeline().subscribe({
      next: (r: any) => {
        const map = r?.data?.divisions || {};
        const divs = Object.keys(map).sort((a, b) => (map[b]?.length || 0) - (map[a]?.length || 0));
        this.divisions.set(divs);
        this.reignsByDivision.set(map);
        if (divs.length) this.selected.set(divs[0]);
        this.loading.set(false);
        this.photos.resolveMissing(Object.values(map).flat().filter((x: any) => !x.photoUrl).map((x: any) => ({ name: x.champion })));
      },
      error: () => { this.error.set('Não consegui carregar (backend rodando?).'); this.loading.set(false); },
    });
  }

  reigns(): any[] { return this.reignsByDivision()[this.selected()] || []; }
  photo(r: any): string { return this.photos.photo(r?.photoUrl, r?.champion); }
  onImgError(ev: Event): void { this.photos.onImgError(ev); }

  reignDays(r: any): number | null {
    if (!r.wonAt) return null;
    const end = r.endedAt ? new Date(r.endedAt) : new Date();
    return Math.max(0, Math.round((end.getTime() - new Date(r.wonAt).getTime()) / 86400000));
  }
}
