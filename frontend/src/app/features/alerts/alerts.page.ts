import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';

@Component({
  selector: 'app-alerts-page',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './alerts.page.html',
  styleUrl: './alerts.page.scss',
})
export class AlertsPage implements OnInit {
  private api = inject(UfcApiService);
  private photos = inject(FighterPhotoService);
  alerts = signal<any[]>([]);
  loading = signal(true);
  error = signal('');

  ngOnInit(): void {
    this.api.alerts().subscribe({
      next: (r: any) => {
        const list = r?.data || [];
        this.alerts.set(list);
        this.loading.set(false);
        this.photos.resolveMissing(list.filter((a: any) => !a.photoUrl).map((a: any) => ({ name: a.fighterName })));
      },
      error: () => { this.error.set('Não consegui carregar (backend rodando?).'); this.loading.set(false); },
    });
  }

  photo(a: any): string { return this.photos.photo(a?.photoUrl, a?.fighterName); }
  onImgError(ev: Event): void { this.photos.onImgError(ev); }
}
