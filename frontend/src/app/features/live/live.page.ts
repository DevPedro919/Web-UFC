import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';
import { label } from '../../core/labels';

@Component({
  selector: 'app-live-page',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './live.page.html',
  styleUrl: './live.page.scss',
})
export class LivePage implements OnInit, OnDestroy {
  private api = inject(UfcApiService);
  private photos = inject(FighterPhotoService);
  event = signal<any>(null);
  loading = signal(true);
  error = signal('');
  now = signal(Date.now());
  private tick: any;
  private refresh: any;

  fights = computed(() => [...(this.event()?.fights || [])]
    .sort((a: any, b: any) => (b.boutOrder ?? 0) - (a.boutOrder ?? 0)));
  mainEvent = computed(() => this.fights()[0] || null);
  isToday = computed(() => (this.event()?.daysUntil ?? 99) <= 0);
  countdown = computed(() => {
    const d = this.event()?.eventDate;
    if (!d) return '';
    const target = new Date(d + 'T21:00:00').getTime();
    const diff = target - this.now();
    if (diff <= 0) return 'AO VIVO / HOJE';
    const days = Math.floor(diff / 86400000);
    const h = Math.floor(diff % 86400000 / 3600000);
    const m = Math.floor(diff % 3600000 / 60000);
    const sec = Math.floor(diff % 60000 / 1000);
    return (days ? days + 'd ' : '') + h + 'h ' + m + 'm ' + sec + 's';
  });

  ngOnInit(): void {
    this.load();
    this.tick = setInterval(() => this.now.set(Date.now()), 1000);
    this.refresh = setInterval(() => this.load(true), 60000);
  }
  ngOnDestroy(): void { clearInterval(this.tick); clearInterval(this.refresh); }

  load(silent = false): void {
    if (!silent) this.loading.set(true);
    this.api.upcomingPredictions(false).subscribe({
      next: (r: any) => {
        const list = r?.data || r || [];
        const ev = list[0] || null;
        this.event.set(ev);
        this.loading.set(false);
        if (ev) this.photos.resolveMissing((ev.fights || []).flatMap((f: any) => [
          { name: f.fighterAName, photoUrl: f.fighterAPhotoUrl },
          { name: f.fighterBName, photoUrl: f.fighterBPhotoUrl },
        ]));
      },
      error: () => { if (!silent) { this.error.set('Não consegui carregar (backend rodando?).'); this.loading.set(false); } },
    });
  }

  photo(url: any, name: any): string { return this.photos.photo(url, name); }
  onImgError(ev: Event): void { this.photos.onImgError(ev); }
  pickLabel(f: any): string {
    const p = f?.prediction;
    if (!p?.pickedWinnerName) return 'Sem palpite';
    return 'Seu palpite: ' + p.pickedWinnerName
      + (p.predictedMethod ? ' · ' + label(p.predictedMethod) : '')
      + (p.predictedRound ? ' R' + p.predictedRound : '');
  }
}
