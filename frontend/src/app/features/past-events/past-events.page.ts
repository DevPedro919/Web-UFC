import { Component, OnDestroy, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { I18nService } from '../../core/services/i18n.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';

interface RecentFight {
  fighterAName?: string | null;
  fighterAPublicId?: string | null;
  fighterAPhotoUrl?: string | null;
  fighterBName?: string | null;
  fighterBPublicId?: string | null;
  fighterBPhotoUrl?: string | null;
  winnerName?: string | null;
  winnerPublicId?: string | null;
  result?: string | null;
  method?: string | null;
  methodLabel?: string | null;
  roundEnded?: number | null;
  timeEnded?: string | null;
  titleFight?: boolean | null;
  division?: string | null;
}

interface RecentEvent {
  name: string;
  eventDate?: string | null;
  city?: string | null;
  country?: string | null;
  arenaName?: string | null;
  fights: RecentFight[];
}

@Component({
  selector: 'app-past-events-page',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './past-events.page.html',
  styleUrl: './past-events.page.scss',
})
export class PastEventsPage implements OnInit, OnDestroy {
  loading = signal(true);
  refreshing = signal(false);
  syncing = signal(false);
  error = signal<string | null>(null);
  syncMsg = signal<string | null>(null);
  events = signal<RecentEvent[]>([]);
  lastUpdated = signal<Date | null>(null);
  expanded = signal<Set<string>>(new Set());

  readonly placeholder = 'athlete-placeholder.svg';
  private timer: any = null;

  constructor(private api: UfcApiService, public i18n: I18nService, private photos: FighterPhotoService) {}

  ngOnInit(): void {
    this.load(false);
    // Auto-refresh so when a new event is synced the list updates (oldest drops, newest appears).
    this.timer = setInterval(() => this.load(true), 60000);
  }

  ngOnDestroy(): void {
    if (this.timer) clearInterval(this.timer);
  }

  load(silent: boolean): void {
    if (silent) this.refreshing.set(true);
    else this.loading.set(true);
    this.error.set(null);

    this.api.recentEvents(10).subscribe({
      next: (r: any) => {
        const list: RecentEvent[] = (r?.data || []).map((e: any) => ({
          ...e,
          fights: Array.isArray(e?.fights) ? e.fights : [],
        }));
        this.events.set(list);
        this.photos.resolveMissing(list.flatMap((e: any) => (e.fights || []).flatMap((f: any) => [
          { name: f.fighterAName, photoUrl: f.fighterAPhotoUrl },
          { name: f.fighterBName, photoUrl: f.fighterBPhotoUrl },
        ]))); 
        // Expand the most recent event by default on first load.
        if (!silent && list.length) {
          const s = new Set<string>();
          s.add(this.key(list[0]));
          this.expanded.set(s);
        }
        this.lastUpdated.set(new Date());
        this.loading.set(false);
        this.refreshing.set(false);
      },
      error: () => {
        this.error.set(this.i18n.lang() === 'en'
          ? 'Could not load recent events. Is the API running?'
          : 'Não foi possível carregar os eventos. A API está rodando?');
        this.loading.set(false);
        this.refreshing.set(false);
      },
    });
  }

  manualRefresh(): void {
    this.load(true);
  }

  syncNow(): void {
    if (this.syncing()) return;
    this.syncing.set(true);
    this.syncMsg.set(this.i18n.lang() === 'en' ? 'Checking for new UFC events...' : 'Verificando novos eventos do UFC...');
    this.api.syncLive(20).subscribe({
      next: (r: any) => {
        const msg = r?.data?.message || (this.i18n.lang() === 'en' ? 'Sync finished.' : 'Sincronização concluída.');
        this.syncMsg.set(msg);
        this.syncing.set(false);
        this.load(true);
      },
      error: () => {
        this.syncMsg.set(this.i18n.lang() === 'en' ? 'Sync failed.' : 'Falha ao sincronizar.');
        this.syncing.set(false);
      },
    });
  }

  key(ev: RecentEvent): string {
    return `${ev.name}|${ev.eventDate || ''}`;
  }

  isExpanded(ev: RecentEvent): boolean {
    return this.expanded().has(this.key(ev));
  }

  toggle(ev: RecentEvent): void {
    const k = this.key(ev);
    const next = new Set(this.expanded());
    if (next.has(k)) next.delete(k); else next.add(k);
    this.expanded.set(next);
  }

  expandAll(): void {
    this.expanded.set(new Set(this.events().map((e) => this.key(e))));
  }

  collapseAll(): void {
    this.expanded.set(new Set());
  }

  location(ev: RecentEvent): string {
    const parts = [ev.city, ev.country].filter((x) => !!x && String(x).trim().length > 0);
    return parts.join(', ');
  }

  isWinner(f: RecentFight, side: 'A' | 'B'): boolean {
    if (!f.winnerName) return false;
    const w = this.norm(f.winnerName);
    const name = side === 'A' ? f.fighterAName : f.fighterBName;
    return !!name && this.norm(name) === w;
  }

  isLoser(f: RecentFight, side: 'A' | 'B'): boolean {
    if (!f.winnerName || f.result !== 'WIN') return false;
    const w = this.norm(f.winnerName);
    const name = side === 'A' ? f.fighterAName : f.fighterBName;
    return !!name && this.norm(name) !== w;
  }

  resultLabel(f: RecentFight, side: 'A' | 'B'): string {
    if (f.result === 'DRAW') return 'DRAW';
    if (f.result === 'NC') return 'NC';
    if (this.isWinner(f, side)) return this.i18n.lang() === 'en' ? 'WIN' : 'VENCEU';
    if (this.isLoser(f, side)) return this.i18n.lang() === 'en' ? 'LOSS' : 'PERDEU';
    return '-';
  }

  photo(side: 'A' | 'B', f: RecentFight): string {
    const url = side === 'A' ? f.fighterAPhotoUrl : f.fighterBPhotoUrl;
    const name = side === 'A' ? f.fighterAName : f.fighterBName;
    return this.photos.photo(url, name);
  }

  onImgError(ev: Event): void {
    this.photos.onImgError(ev);
  }

  methodShort(f: RecentFight): string {
    const m = (f.method || '').toUpperCase();
    if (m.includes('SUBMISSION')) return 'SUB';
    if (m.includes('TECHNICAL_KNOCKOUT') || m === 'TKO') return 'TKO';
    if (m.includes('KNOCKOUT') || m === 'KO') return 'KO';
    if (m.includes('DECISION_UNANIMOUS')) return 'DEC';
    if (m.includes('DECISION_SPLIT')) return 'SD';
    if (m.includes('DECISION_MAJORITY')) return 'MD';
    if (m.includes('DISQUALIFICATION') || m === 'DQ') return 'DQ';
    if (m.includes('NO_CONTEST') || m === 'NC') return 'NC';
    if (m.includes('DRAW')) return 'DRAW';
    return f.methodLabel || f.method || '-';
  }

  timeLabel(f: RecentFight): string {
    const r = f.roundEnded != null ? `R${f.roundEnded}` : null;
    const t = f.timeEnded && f.timeEnded.trim() ? f.timeEnded.trim() : null;
    if (r && t) return `${r} • ${t}`;
    return r || t || (this.i18n.lang() === 'en' ? 'Time N/A' : 'Tempo N/D');
  }

  private norm(v?: string | null): string {
    return (v || '')
      .normalize('NFD')
      .replace(/\p{M}/gu, '')
      .toLowerCase()
      .replace(/[^a-z0-9 ]/g, ' ')
      .replace(/\s+/g, ' ')
      .trim();
  }
}