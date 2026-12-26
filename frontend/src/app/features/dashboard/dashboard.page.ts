import { Component, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { I18nService } from '../../core/services/i18n.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './dashboard.page.html',
  styleUrl: './dashboard.page.scss',
})
export class DashboardPage implements OnInit {
  athletesCount = signal<number | null>(null);
  cardsCount = signal<number | null>(null);
  apiOnline = signal<boolean | null>(null);
  nextEvent = signal<any>(null);
  alertsCount = signal<number | null>(null);
  topAlert = signal<any>(null);
  points = signal<number | null>(null);
  accuracy = signal<number | null>(null);

  constructor(
    private api: UfcApiService,
    public i18n: I18nService,
  ) {}

  ngOnInit(): void {
    this.api.health().subscribe({
      next: (h: any) => {
        const st = String(h?.status || h?.data?.status || 'UP').toUpperCase();
        this.apiOnline.set(st === 'UP' || st === 'OK' || st === 'HEALTHY');
      },
      error: () => this.apiOnline.set(false),
    });

    this.api.athletes({ size: 1 }).subscribe({
      next: (r: any) => {
        const total = r?.meta?.totalElements ?? r?.totalElements ?? r?.data?.totalElements ?? null;
        if (typeof total === 'number') this.athletesCount.set(total);
      },
      error: () => {},
    });

    this.api.upcomingPredictions(false).subscribe({
      next: (r: any) => { const list = r?.data || r || []; this.nextEvent.set(list[0] || null); },
      error: () => {},
    });
    this.api.alerts().subscribe({
      next: (r: any) => { const list = r?.data || []; this.alertsCount.set(list.length); this.topAlert.set(list[0] || null); },
      error: () => {},
    });
    this.api.predictionStats().subscribe({
      next: (r: any) => { const d = r?.data || r; this.points.set(d?.points ?? null); this.accuracy.set(d?.accuracyPct ?? null); },
      error: () => {},
    });

    this.api.eventCards({ size: 50 }).subscribe({
      next: (r: any) => {
        const list = r?.data || [];
        this.cardsCount.set(Array.isArray(list) ? list.length : 0);
      },
      error: () => {},
    });
  }
}
