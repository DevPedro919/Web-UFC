import { Component, OnInit, signal, computed, ElementRef, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { I18nService } from '../../core/services/i18n.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';

interface RecentFight {
  fighterAName?: string | null; fighterAPublicId?: string | null; fighterAPhotoUrl?: string | null;
  fighterBName?: string | null; fighterBPublicId?: string | null; fighterBPhotoUrl?: string | null;
  winnerName?: string | null; winnerPublicId?: string | null;
  result?: string | null; methodLabel?: string | null; roundEnded?: number | null; timeEnded?: string | null;
  division?: string | null;
}
interface RecentEvent { name: string; eventDate?: string | null; city?: string | null; country?: string | null; fights: RecentFight[]; }
interface FighterPick { key: string; publicId?: string | null; name: string; photoUrl?: string | null; division?: string | null; sourceFight?: string; }
interface OpponentPick { publicId: string; name: string; nickname?: string; division?: string; photoUrl?: string; rankingPosition?: number | null; champion?: boolean | null; }
interface PlanRow {
  fighter: FighterPick;
  status: 'idle' | 'picked';
  selected?: OpponentPick | null;
  query: string;
  results: OpponentPick[];
  searching: boolean;
  searchOpen: boolean;
}

@Component({
  selector: 'app-next-fights-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './next-fights.page.html',
  styleUrl: './next-fights.page.scss',
})
export class NextFightsPage implements OnInit {
  loadingEvents = signal(true);
  events = signal<RecentEvent[]>([]);
  selectedEventKey = signal('');
  eventOpen = signal(false);
  mode = signal<'all' | 'selected'>('all');
  selectedIds = signal<Set<string>>(new Set());
  plan = signal<PlanRow[]>([]);
  filter = signal('');
  msg = signal<string | null>(null);

  readonly placeholder = 'athlete-placeholder.svg';

  selectedEvent = computed(() => this.events().find(e => this.key(e) === this.selectedEventKey()) || null);

  fighters = computed<FighterPick[]>(() => {
    const ev = this.selectedEvent();
    if (!ev) return [];
    const map = new Map<string, FighterPick>();
    for (const f of (ev.fights || [])) {
      const add = (id?: string | null, name?: string | null, photo?: string | null) => {
        const cleanName = (name || '').trim();
        if (!cleanName) return;
        const key = (id && id.trim()) ? id.trim() : `name:${cleanName.toLowerCase()}`;
        if (!map.has(key)) map.set(key, { key, publicId: id || null, name: cleanName, photoUrl: photo || null, division: f.division || null, sourceFight: `${f.fighterAName || '?'} vs ${f.fighterBName || '?'}` });
      };
      add(f.fighterAPublicId, f.fighterAName, f.fighterAPhotoUrl);
      add(f.fighterBPublicId, f.fighterBName, f.fighterBPhotoUrl);
    }
    return Array.from(map.values());
  });

  visibleFighters = computed(() => {
    const q = this.filter().trim().toLowerCase();
    const list = this.fighters();
    return q ? list.filter(f => f.name.toLowerCase().includes(q)) : list;
  });

  selectedCount = computed(() => this.mode() === 'all' ? this.fighters().length : this.selectedIds().size);

  private pendingEventKey: string | null = null;
  private searchTimers = new Map<number, any>();

  constructor(private api: UfcApiService, public i18n: I18nService, private route: ActivatedRoute, private host: ElementRef<HTMLElement>, private photos: FighterPhotoService) {
    this.pendingEventKey = this.route.snapshot.queryParamMap.get('event');
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(ev: MouseEvent): void {
    const target = ev.target as Node;
    if (this.eventOpen()) {
      const el = this.host.nativeElement.querySelector('.event-combo');
      if (el && !el.contains(target)) this.eventOpen.set(false);
    }
    // close any open opponent search that was clicked outside
    const openIdx = this.plan().findIndex(r => r.searchOpen);
    if (openIdx >= 0) {
      const el = this.host.nativeElement.querySelector(`[data-opp-picker="${openIdx}"]`);
      if (el && !el.contains(target)) this.patchRow(openIdx, { searchOpen: false });
    }
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    this.eventOpen.set(false);
    this.plan.update(list => list.map(r => r.searchOpen ? { ...r, searchOpen: false } : r));
  }

  ngOnInit(): void {
    this.api.recentEvents(10).subscribe({
      next: (r: any) => {
        const list: RecentEvent[] = (r?.data || []).map((e: any) => ({ ...e, fights: Array.isArray(e?.fights) ? e.fights : [] }));
        this.events.set(list);
        this.photos.resolveMissing(list.flatMap((e: any) => (e.fights || []).flatMap((f: any) => [
          { name: f.fighterAName, photoUrl: f.fighterAPhotoUrl },
          { name: f.fighterBName, photoUrl: f.fighterBPhotoUrl },
        ]))); 
        if (list.length) {
          const wanted = this.pendingEventKey;
          const match = wanted ? list.find(e => this.key(e) === wanted) : null;
          this.selectedEventKey.set(this.key(match || list[0]));
          this.selectAll();
        }
        this.loadingEvents.set(false);
      },
      error: () => { this.loadingEvents.set(false); this.msg.set(this.i18n.lang() === 'en' ? 'Could not load events.' : 'Não foi possível carregar os eventos.'); }
    });
  }

  key(ev: RecentEvent): string { return `${ev.name}|${ev.eventDate || ''}`; }

  toggleEventOpen(): void { this.eventOpen.update(v => !v); }

  selectEvent(ev: RecentEvent): void {
    this.selectedEventKey.set(this.key(ev));
    this.eventOpen.set(false);
    this.plan.set([]);
    this.msg.set(null);
    this.selectAll();
  }

  onEventChange(v: string): void {
    this.selectedEventKey.set(v);
    this.plan.set([]);
    this.msg.set(null);
    this.selectAll();
  }

  setMode(m: 'all' | 'selected'): void { this.mode.set(m); this.msg.set(null); }

  isSelected(id: string): boolean { return this.selectedIds().has(id); }

  toggleFighter(id: string): void {
    const next = new Set(this.selectedIds());
    if (next.has(id)) next.delete(id); else next.add(id);
    this.selectedIds.set(next);
  }

  selectAll(): void { this.selectedIds.set(new Set(this.fighters().map(f => f.key))); }
  clearSelection(): void { this.selectedIds.set(new Set()); }

  targetFighters(): FighterPick[] {
    const all = this.fighters();
    if (this.mode() === 'all') return all;
    const ids = this.selectedIds();
    return all.filter(f => ids.has(f.key));
  }

  generate(): void {
    const targets = this.targetFighters();
    if (!targets.length) {
      this.msg.set(this.i18n.lang() === 'en' ? 'Select at least one fighter.' : 'Selecione pelo menos um lutador.');
      return;
    }
    this.msg.set(null);
    const rows: PlanRow[] = targets.map(f => ({
      fighter: f,
      status: 'idle',
      selected: null,
      query: '',
      results: [],
      searching: false,
      searchOpen: false,
    }));
    this.plan.set(rows);
  }

  private patchRow(idx: number, patch: Partial<PlanRow>): void {
    this.plan.update(list => list.map((r, i) => i === idx ? { ...r, ...patch } : r));
  }

  onOpponentQueryChange(rowIdx: number, value: string): void {
    this.patchRow(rowIdx, { query: value, searchOpen: true });
    const q = (value || '').trim();
    const prev = this.searchTimers.get(rowIdx);
    if (prev) clearTimeout(prev);
    if (q.length < 2) {
      this.patchRow(rowIdx, { results: [], searching: false, searchOpen: false });
      return;
    }
    this.patchRow(rowIdx, { searching: true });
    const timer = setTimeout(() => {
      this.api.athletes({ q, size: 8 }).subscribe({
        next: (r: any) => {
          const items: OpponentPick[] = (r?.data || []).map((a: any) => ({
            publicId: a.publicId,
            name: a.name,
            nickname: a.nickname,
            division: a.division,
            photoUrl: a.photoUrl,
            champion: a.champion,
            rankingPosition: a.rankingPosition,
          })).filter((a: OpponentPick) => !!a.publicId && !!a.name);
          // don't suggest the same fighter as opponent
          const selfKey = this.plan()[rowIdx]?.fighter?.publicId;
          const filtered = items.filter(a => !selfKey || a.publicId !== selfKey);
          this.photos.resolveMissing(filtered);
          this.patchRow(rowIdx, { results: filtered, searching: false, searchOpen: true });
        },
        error: () => { this.patchRow(rowIdx, { results: [], searching: false, searchOpen: false }); }
      });
    }, 250);
    this.searchTimers.set(rowIdx, timer);
  }

  pickOpponent(rowIdx: number, opp: OpponentPick): void {
    this.patchRow(rowIdx, { selected: opp, status: 'picked', query: '', results: [], searchOpen: false, searching: false });
  }

  clearOpponent(rowIdx: number): void {
    this.patchRow(rowIdx, { selected: null, status: 'idle', query: '', results: [], searchOpen: false });
  }

  openOpponentSearch(rowIdx: number): void {
    // close others
    this.plan.update(list => list.map((r, i) => ({ ...r, searchOpen: i === rowIdx ? r.searchOpen : false })));
    const row = this.plan()[rowIdx];
    if (row && row.query.trim().length >= 2 && row.results.length) this.patchRow(rowIdx, { searchOpen: true });
  }

  pickedCount(): number { return this.plan().filter(r => !!r.selected).length; }
  totalPlan(): number { return this.plan().length; }
  completionPct(): number { const t = this.totalPlan(); return t ? Math.round((this.pickedCount() / t) * 100) : 0; }

  printPlan(): void {
    window.print();
  }

  copyPlan(): void {
    const ev = this.selectedEvent();
    const lines: string[] = [];
    lines.push(this.i18n.lang() === 'en' ? `Next fights plan - ${ev?.name || ''}` : `Plano de próximas lutas - ${ev?.name || ''}`);
    for (const r of this.plan()) {
      if (!r.selected) continue;
      lines.push(`${r.fighter.name} vs ${r.selected.name}`);
    }
    const text = lines.join('\n');
    if (navigator?.clipboard?.writeText) {
      navigator.clipboard.writeText(text).then(() => {
        this.msg.set(this.i18n.lang() === 'en' ? 'Plan copied to clipboard.' : 'Plano copiado.');
      }).catch(() => this.fallbackCopy(text));
    } else {
      this.fallbackCopy(text);
    }
  }

  private fallbackCopy(text: string): void {
    try { const ta = document.createElement('textarea'); ta.value = text; document.body.appendChild(ta); ta.select(); document.execCommand('copy'); document.body.removeChild(ta); this.msg.set(this.i18n.lang() === 'en' ? 'Plan copied.' : 'Plano copiado.'); } catch { this.msg.set(text); }
  }

  photo(url?: string | null, name?: string | null): string { return this.photos.photo(url, name); }
  onImgError(ev: Event): void { this.photos.onImgError(ev); }
}
