import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { CountryFlagService } from '../../core/services/country-flag.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';

@Component({
  selector: 'app-api-status-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './api-status.page.html',
  styleUrl: './api-status.page.scss'
})
export class ApiStatusPage implements OnInit {
  health = signal<any>(null);
  quality = signal<any>(null);
  consistency = signal<any>(null);
  runs = signal<any[]>([]);
  conflicts = signal<any[]>([]);
  athletes = signal<any[]>([]);
  selected = signal<any>(null);
  fights = signal<any[]>([]);
  stats = signal<any>(null);
  completeness = signal<any>(null);
  loading = signal(true);
  detailLoading = signal(false);
  syncing = signal(false);
  backfillingPhotos = signal(false);
  refreshingRoster = signal(false);
  dedupingFights = signal(false);
  syncMessage = signal('');
  error = signal('');
  q = signal('');

  constructor(private api: UfcApiService, private flags: CountryFlagService, private photos: FighterPhotoService) {}
  flagUrl(nat?: string | null): string | null { return this.flags.resolve(nat).flagUrl; }
  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    this.api.health().subscribe({ next: (h: any) => this.health.set(h), error: () => this.health.set({ status: 'DOWN' }) });
    this.api.quality().subscribe({ next: (v: any) => this.quality.set(v?.data || v), error: () => {} });
    this.api.consistency().subscribe({ next: (v: any) => this.consistency.set(v?.data || v), error: () => {} });
    this.api.runs().subscribe({ next: (v: any) => this.runs.set(this.arr(v)), error: () => {} });
    this.api.conflicts('OPEN').subscribe({ next: (v: any) => this.conflicts.set(this.arr(v)), error: () => {} });
    this.api.athletes({ size: 100, sort: 'name', direction: 'asc' }).subscribe({
      next: (r: any) => { const list = this.arr(r); this.athletes.set(list); this.photos.resolveMissing(list); this.loading.set(false); if (list.length) this.select(list[0]); },
      error: () => { this.error.set('Não foi possível conectar na API em http://localhost:8080. Inicie o backend.'); this.loading.set(false); }
    });
  }

  search(value: string): void {
    this.q.set(value);
    this.api.athletes({ q: value, size: 100, sort: 'name', direction: 'asc' }).subscribe({ next: (r: any) => { const list = this.arr(r); this.athletes.set(list); this.photos.resolveMissing(list); }, error: () => {} });
  }

  select(a: any): void {
    this.selected.set(a);
    this.detailLoading.set(true);
    this.api.fights(a.publicId, { limit: 100, scope: 'ALL' }).subscribe({ next: (r: any) => this.fights.set(this.dedupeFightList(this.arr(r))), error: () => this.fights.set([]) });
    this.api.athleteStats(a.publicId).subscribe({ next: (s: any) => this.stats.set(s?.data || s), error: () => this.stats.set(null) });
    this.api.completeness(a.publicId).subscribe({ next: (c: any) => { this.completeness.set(c?.data || c); this.detailLoading.set(false); }, error: () => { this.completeness.set(null); this.detailLoading.set(false); } });
  }

  syncNow(): void {
    if (this.syncing()) return;
    this.syncing.set(true);
    this.syncMessage.set('Verificando novos eventos e lutas...');
    this.api.syncLive(60).subscribe({
      next: (res: any) => {
        const msg = res?.data?.message || 'Atualização concluída.';
        this.syncMessage.set(msg);
        this.syncing.set(false);
        this.load();
      },
      error: (err: any) => {
        this.syncMessage.set(err?.error?.message || 'Erro ao atualizar a API.');
        this.syncing.set(false);
      }
    });
  }

  backfillPhotos(): void {
    if (this.backfillingPhotos()) return;
    this.backfillingPhotos.set(true);
    this.syncMessage.set('Buscando fotos ESPN dos lutadores sem foto...');
    this.api.backfillEspnPhotos(200).subscribe({
      next: (res: any) => {
        this.syncMessage.set(res?.data?.message || 'Fotos ESPN preenchidas.');
        this.backfillingPhotos.set(false);
        this.load();
      },
      error: (err: any) => {
        this.syncMessage.set(err?.error?.message || 'Erro ao preencher fotos ESPN (backend reiniciado?).');
        this.backfillingPhotos.set(false);
      }
    });
  }

  refreshRosterStatus(): void {
    if (this.refreshingRoster()) return;
    this.refreshingRoster.set(true);
    this.syncMessage.set('Reclassificando lutadores (ativos, demitidos, inativos)...');
    this.api.refreshRosterStatus(false).subscribe({
      next: (res: any) => {
        this.syncMessage.set(res?.data?.message || 'Status dos lutadores atualizado.');
        this.refreshingRoster.set(false);
        this.load();
      },
      error: (err: any) => {
        this.syncMessage.set(err?.error?.message || 'Erro ao reclassificar lutadores (backend reiniciado?).');
        this.refreshingRoster.set(false);
      }
    });
  }

  dedupeFights(): void {
    if (this.dedupingFights()) return;
    this.dedupingFights.set(true);
    this.syncMessage.set('Procurando e removendo lutas duplicadas...');
    this.api.dedupeFights(false).subscribe({
      next: (res: any) => {
        this.syncMessage.set(res?.data?.message || 'Lutas duplicadas removidas.');
        this.dedupingFights.set(false);
        this.load();
      },
      error: (err: any) => {
        this.syncMessage.set(err?.error?.message || 'Erro ao remover duplicadas (backend reiniciado?).');
        this.dedupingFights.set(false);
      }
    });
  }

  /** Display safety net: same opponent + same date/event is one fight, not two. */
  private dedupeFightList(list: any[]): any[] {
    const norm = (s: any) => String(s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '')
      .toLowerCase().replace(/[^a-z0-9 ]/g, ' ').replace(/\s+/g, ' ').trim();
    const seen = new Set<string>();
    return list.filter((f: any) => {
      const opp = norm(f?.opponentName);
      const date = String(f?.eventDate || '');
      const ev = norm(f?.eventName);
      const ufcNum = ev.match(/\bufc\s+(\d+)\b/)?.[1];
      const key = opp + '|' + (date || (ufcNum ? 'ufc ' + ufcNum : ev));
      if (seen.has(key)) return false;
      seen.add(key);
      return true;
    });
  }

  private arr(v: any): any[] {
    if (Array.isArray(v)) return v;
    if (Array.isArray(v?.data)) return v.data;
    if (Array.isArray(v?.content)) return v.content;
    return [];
  }

  photo(a: any): string {
    return this.photos.photo(a?.photoUrl, a?.name);
  }

  onImgError(e: Event): void {
    this.photos.onImgError(e);
  }

  wins(a: any): number { return a?.record?.wins ?? a?.wins ?? 0; }
  losses(a: any): number { return a?.record?.losses ?? a?.losses ?? 0; }
  draws(a: any): number { return a?.record?.draws ?? a?.draws ?? 0; }
  ncs(a: any): number { return a?.record?.noContests ?? a?.noContests ?? 0; }
  record(a: any): string { return `${this.wins(a)}-${this.losses(a)}-${this.draws(a)}` + (this.ncs(a) ? ` (${this.ncs(a)} NC)` : ''); }

  pct(v: number | null | undefined): string {
    if (v == null || isNaN(v as any)) return '-';
    const n = v > 1 ? v : v * 100;
    return n.toFixed(1).replace(/\.0$/, '') + '%';
  }
  pctPlain(v: number | null | undefined): string {
    if (v == null || isNaN(v as any)) return '-';
    return (v > 1 ? v : v * 100).toFixed(0) + '%';
  }
  num(v: number | null | undefined, digits = 2): string {
    if (v == null || isNaN(v as any)) return '-';
    return Number(Number(v).toFixed(digits)).toString();
  }

  statusLabel(s: string | null | undefined): string {
    const m: any = { ACTIVE: 'Ativo', INACTIVE: 'Inativo', RETIRED: 'Aposentado' };
    return m[s || ''] || s || '-';
  }

  missingFields(c: any): string[] {
    const f = c?.fields;
    if (!f) return c?.missingFields || [];
    return Object.keys(f).filter(k => !f[k]);
  }
  completenessPct(c: any): number {
    if (!c) return 0;
    if (c.completenessPct != null) return c.completenessPct;
    if (c.completenessScore != null) return c.completenessScore * 100;
    return 0;
  }
  age(dob: string | null | undefined): string {
    if (!dob) return '-';
    const d = new Date(dob); if (isNaN(d.getTime())) return '-';
    const now = new Date();
    let age = now.getFullYear() - d.getFullYear();
    const m = now.getMonth() - d.getMonth();
    if (m < 0 || (m === 0 && now.getDate() < d.getDate())) age--;
    return age + ' anos';
  }
  fmtDate(d: string | null | undefined): string {
    if (!d) return '-';
    const dt = new Date(d + 'T00:00:00'); if (isNaN(dt.getTime())) return d;
    return dt.toLocaleDateString('pt-BR');
  }
  fmtDateTime(d: string | null | undefined): string {
    if (!d) return '-';
    const dt = new Date(d); if (isNaN(dt.getTime())) return d;
    return dt.toLocaleString('pt-BR');
  }
  resultLabel(r: string | null | undefined): string {
    const m: any = { WIN: 'Vitória', LOSS: 'Derrota', DRAW: 'Empate', NC: 'Sem resultado', NO_CONTEST: 'Sem resultado' };
    return m[r || ''] || r || '-';
  }
}
