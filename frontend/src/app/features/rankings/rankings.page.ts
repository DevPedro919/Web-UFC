import { Component, OnInit, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { CountryFlagService } from '../../core/services/country-flag.service';
import { I18nService } from '../../core/services/i18n.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';

export interface RankingRow {
  type: 'DIVISION' | 'POUND_FOR_POUND';
  division: string;
  position: number;
  champion: boolean;
  formerChampion: boolean;
  effectiveDate: string;
  athletePublicId: string;
  athleteName: string;
  athleteNickname?: string;
  athleteNationality?: string;
  athletePhotoUrl?: string;
}

@Component({
  selector: 'app-rankings-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <section class="rankings-page">
      <header class="hero">
        <div>
          <p class="kicker"><span class="kicker-line"></span>UFC Analytics</p>
          <h2>
            {{ i18n.lang() === 'en' ? 'Official' : 'Rankings' }}
            <span class="accent">{{ i18n.lang() === 'en' ? 'Rankings' : 'Atuais' }}</span>
          </h2>
          <p class="lead">
            {{ i18n.lang() === 'en'
              ? 'Top 15 across all divisions and Men/Women Pound-for-Pound for both Media and Meta.'
              : 'Top 15 de todas as categorias e P4P Masculino & Feminino tanto na Mídia quanto na Meta.' }}
          </p>
        </div>

        <div class="hero-controls">
          <div class="tabs-stack">
            <div class="mode-tabs" role="tablist">
              <button type="button" class="tab-btn" [class.active]="sourceTab() === 'MEDIA'" (click)="sourceTab.set('MEDIA')">
                {{ i18n.lang() === 'en' ? 'Media (Official)' : 'Ranking da Mídia' }}
              </button>
              <button type="button" class="tab-btn" [class.active]="sourceTab() === 'META'" (click)="sourceTab.set('META')">
                {{ i18n.lang() === 'en' ? 'Meta (Analytics)' : 'Ranking da Meta' }}
              </button>
            </div>

            <div class="mode-tabs" role="tablist">
              <button type="button" class="tab-btn" [class.active]="scopeTab() === 'DIVISION'" (click)="scopeTab.set('DIVISION')">
                {{ i18n.lang() === 'en' ? 'Divisions (Top 15)' : 'Categorias (Top 15)' }}
                <span class="tab-count">{{ activeDivisionRows().length }}</span>
              </button>
              <button type="button" class="tab-btn" [class.active]="scopeTab() === 'POUND_FOR_POUND'" (click)="scopeTab.set('POUND_FOR_POUND')">
                {{ i18n.lang() === 'en' ? 'P4P Men & Women' : 'P4P Masc. & Fem.' }}
                <span class="tab-count">{{ activeP4pRows().length }}</span>
              </button>
            </div>
          </div>

          <div class="controls-row">
            <button type="button" class="btn-sync" [disabled]="syncing()" (click)="syncFromUfc()">
              {{ syncing()
                ? (i18n.lang() === 'en' ? 'Syncing Rankings...' : 'Atualizando Rankings...')
                : (i18n.lang() === 'en' ? '↻ Sync UFC.com.br + Meta' : '↻ Atualizar Mídia & Meta') }}
            </button>
            <input
              class="search-input"
              type="search"
              [ngModel]="query()"
              (ngModelChange)="query.set($event)"
              [placeholder]="i18n.lang() === 'en' ? 'Filter fighter or division...' : 'Buscar lutador ou categoria...'"
            />
          </div>
          @if (syncMsg()) {
            <span class="sync-note">{{ syncMsg() }}</span>
          }
        </div>
      </header>

      @if (loading()) {
        <div class="empty">{{ i18n.lang() === 'en' ? 'Loading rankings...' : 'Carregando rankings...' }}</div>
      } @else if (scopeTab() === 'DIVISION') {
        <div class="division-pills">
          <button type="button" class="pill" [class.active]="selectedDiv() === 'ALL'" (click)="selectedDiv.set('ALL')">
            {{ i18n.lang() === 'en' ? 'All Divisions' : 'Todas' }}
          </button>
          @for (div of divisionNames(); track div) {
            <button type="button" class="pill" [class.active]="selectedDiv() === div" (click)="selectedDiv.set(div)">
              {{ div }}
            </button>
          }
        </div>

        <div class="divisions-grid">
          @for (group of filteredDivisions(); track group.division) {
            <article class="div-card">
              <div class="div-head">
                <h3>{{ group.division }}</h3>
                @if (group.rows[0]?.effectiveDate) {
                  <span class="eff-date">{{ group.rows[0].effectiveDate }}</span>
                }
              </div>

              <ul class="rank-list">
                @for (row of group.rows; track row.athletePublicId + '-' + row.position) {
                  <li class="rank-row" [class.is-champ]="row.champion || row.position === 0">
                    <span class="pos-badge" [class.champ]="row.champion || row.position === 0">
                      {{ (row.champion || row.position === 0) ? 'C' : '#' + row.position }}
                    </span>

                    <img class="fighter-photo" [src]="photo(row)" [alt]="row.athleteName" loading="lazy" (error)="onImgError($event)" />

                    @if (flagUrl(row.athleteNationality); as fUrl) {
                      <img class="flag-img" [src]="fUrl" [alt]="row.athleteNationality || ''" />
                    }

                    <div class="fighter-info">
                      <strong>{{ row.athleteName }}</strong>
                      @if (row.athleteNickname) {
                        <span class="nick">"{{ row.athleteNickname }}"</span>
                      }
                    </div>

                    @if (crossBadgeFor(row.athletePublicId); as cross) {
                      <span class="meta-pill">{{ cross }}</span>
                    }
                  </li>
                }
              </ul>
            </article>
          }
        </div>

        @if (!filteredDivisions().length) {
          <div class="empty">{{ i18n.lang() === 'en' ? 'No ranked fighters match your filter.' : 'Nenhum lutador encontrado para esse filtro.' }}</div>
        }
      } @else {
        <div class="p4p-grid">
          @for (group of filteredP4pGroups(); track group.division) {
            <article class="div-card p4p-card">
              <div class="div-head">
                <h3>{{ group.division }}</h3>
                @if (group.rows[0]?.effectiveDate) {
                  <span class="eff-date">{{ group.rows[0].effectiveDate }}</span>
                }
              </div>

              <ul class="rank-list">
                @for (row of group.rows; track row.athletePublicId + '-' + row.position) {
                  <li class="rank-row" [class.is-champ]="row.position === 1">
                    <span class="pos-badge" [class.champ]="row.position === 1">#{{ row.position }}</span>

                    <img class="fighter-photo" [src]="photo(row)" [alt]="row.athleteName" loading="lazy" (error)="onImgError($event)" />

                    @if (flagUrl(row.athleteNationality); as fUrl) {
                      <img class="flag-img" [src]="fUrl" [alt]="row.athleteNationality || ''" />
                    }

                    <div class="fighter-info">
                      <strong>{{ row.athleteName }}</strong>
                      @if (row.athleteNickname) {
                        <span class="nick">"{{ row.athleteNickname }}"</span>
                      }
                    </div>

                    @if (divisionBadgeFor(row.athletePublicId); as divInfo) {
                      <span class="media-pill">{{ divInfo }}</span>
                    }
                  </li>
                }
              </ul>
            </article>
          }
        </div>

        @if (!filteredP4pGroups().length) {
          <div class="empty">{{ i18n.lang() === 'en' ? 'No P4P rankings found.' : 'Nenhum ranking P4P encontrado.' }}</div>
        }
      }
    </section>
  `,
  styles: [`
    .rankings-page { display: flex; flex-direction: column; gap: 1.25rem; color: var(--text); }
    .hero { display: flex; justify-content: space-between; align-items: flex-end; flex-wrap: wrap; gap: 1.25rem; padding: 1.35rem 1.5rem; border-radius: 14px; background: var(--hero-bg); border: 1px solid var(--line); }
    .kicker { display: flex; align-items: center; gap: .5rem; font-size: .74rem; font-weight: 800; text-transform: uppercase; letter-spacing: .12em; color: var(--red-soft); margin: 0 0 .3rem; }
    .kicker-line { width: 22px; height: 2px; background: var(--red); }
    h2 { font-family: 'Barlow Condensed', sans-serif; font-size: 2.1rem; font-weight: 900; text-transform: uppercase; margin: 0; line-height: 1; }
    .accent { color: var(--red-soft); }
    .lead { margin: .4rem 0 0; color: var(--text-muted); font-size: .9rem; }

    .hero-controls { display: flex; flex-direction: column; gap: .6rem; align-items: flex-end; }
    .tabs-stack { display: flex; gap: .6rem; flex-wrap: wrap; justify-content: flex-end; }
    .controls-row { display: flex; align-items: center; gap: .55rem; flex-wrap: wrap; justify-content: flex-end; }
    .btn-sync { background: var(--chip-bg-2); color: var(--text); border: 1px solid var(--line-strong); border-radius: 8px; padding: .5rem .85rem; font-size: .8rem; font-weight: 700; cursor: pointer; }
    .btn-sync:hover:not(:disabled) { border-color: var(--red); }
    .btn-sync:disabled { opacity: .6; cursor: wait; }
    .sync-note { font-size: .75rem; color: var(--gold); font-weight: 600; }
    .mode-tabs { display: inline-flex; gap: .35rem; background: var(--chip-bg); padding: .28rem; border-radius: 10px; border: 1px solid var(--line); flex-wrap: wrap; }
    .tab-btn { display: inline-flex; align-items: center; gap: .45rem; background: transparent; color: var(--text-soft); border: 0; border-radius: 7px; padding: .46rem .82rem; font-size: .8rem; font-weight: 700; cursor: pointer; transition: all 140ms ease; }
    .tab-btn.active { background: var(--red); color: #fff; }
    .tab-count { font-size: .7rem; opacity: .85; background: rgba(0,0,0,.22); padding: .1rem .4rem; border-radius: 999px; }
    .search-input { min-width: 240px; padding: .52rem .85rem; border-radius: 8px; border: 1px solid var(--line-strong); background: var(--chip-bg); color: var(--text); font-size: .85rem; }

    .division-pills { display: flex; flex-wrap: wrap; gap: .4rem; }
    .pill { background: var(--chip-bg); color: var(--text-soft); border: 1px solid var(--line); border-radius: 999px; padding: .36rem .82rem; font-size: .78rem; font-weight: 700; cursor: pointer; }
    .pill.active { background: rgba(225, 6, 0, .16); color: var(--text); border-color: var(--red); }

    .divisions-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(330px, 1fr)); gap: 1rem; }
    .p4p-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(400px, 1fr)); gap: 1rem; }
    .div-card { background: var(--surface); border: 1px solid var(--line); border-radius: 14px; padding: 1rem 1.1rem; display: flex; flex-direction: column; gap: .65rem; box-shadow: var(--shadow); }
    .div-head { display: flex; justify-content: space-between; align-items: center; border-bottom: 1px solid var(--line); padding-bottom: .5rem; }
    .div-head h3 { margin: 0; font-family: 'Barlow Condensed', sans-serif; font-size: 1.4rem; font-weight: 800; text-transform: uppercase; letter-spacing: .03em; }
    .eff-date { font-size: .72rem; color: var(--text-muted); }

    .rank-list { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: .32rem; }
    .rank-row { display: flex; align-items: center; gap: .55rem; padding: .42rem .55rem; border-radius: 8px; background: var(--chip-bg); border: 1px solid transparent; }
    .rank-row.is-champ { background: linear-gradient(90deg, rgba(212, 177, 90, .14) 0%, var(--chip-bg) 100%); border-color: rgba(212, 177, 90, .35); }
    .pos-badge { min-width: 30px; text-align: center; font-family: 'Barlow Condensed', sans-serif; font-size: .95rem; font-weight: 800; color: var(--text-soft); background: rgba(255,255,255,.04); border: 1px solid var(--line); border-radius: 5px; padding: .12rem .3rem; }
    .pos-badge.champ { background: #d4af37; color: #090a0f; border-color: #d4af37; }
    .flag-img { width: 18px; height: 12px; object-fit: cover; border-radius: 2px; flex-shrink: 0; }
    .fighter-photo { width: 34px; height: 34px; object-fit: cover; object-position: top center; border-radius: 50%; flex-shrink: 0; background: var(--chip-bg-2); border: 1px solid var(--line); }
    .fighter-info { flex: 1; min-width: 0; display: flex; align-items: baseline; gap: .4rem; flex-wrap: wrap; }
    .fighter-info strong { font-size: .88rem; color: var(--text); }
    .nick { font-size: .76rem; color: var(--text-muted); font-style: italic; }

    .meta-pill { font-size: .7rem; font-weight: 800; color: var(--gold); background: rgba(212, 177, 90, .14); border: 1px solid rgba(212, 177, 90, .3); padding: .14rem .45rem; border-radius: 999px; white-space: nowrap; }
    .media-pill { font-size: .7rem; font-weight: 700; color: var(--text-soft); background: var(--chip-bg-2); border: 1px solid var(--line); padding: .14rem .48rem; border-radius: 999px; white-space: nowrap; }
    .empty { padding: 2rem; text-align: center; background: var(--surface); border: 1px dashed var(--line-strong); border-radius: 12px; color: var(--text-muted); }

    @media (max-width: 720px) {
      .hero-controls, .tabs-stack { align-items: stretch; width: 100%; }
      .search-input { min-width: 0; width: 100%; }
      .p4p-grid { grid-template-columns: 1fr; }
    }
  `],
})
export class RankingsPage implements OnInit {
  sourceTab = signal<'MEDIA' | 'META'>('MEDIA');
  scopeTab = signal<'DIVISION' | 'POUND_FOR_POUND'>('DIVISION');
  selectedDiv = signal<string>('ALL');
  query = signal<string>('');
  loading = signal<boolean>(true);
  syncing = signal<boolean>(false);
  syncMsg = signal<string>('');

  mediaDivRows = signal<RankingRow[]>([]);
  mediaP4pRows = signal<RankingRow[]>([]);
  metaDivRows = signal<RankingRow[]>([]);
  metaP4pRows = signal<RankingRow[]>([]);

  constructor(
    private api: UfcApiService,
    private flags: CountryFlagService,
    public i18n: I18nService,
    private photos: FighterPhotoService,
  ) {}

  ngOnInit(): void {
    this.loadRankings(true);
  }

  loadRankings(autoSyncIfMissing = false): void {
    this.loading.set(true);
    let done = 0;
    const finish = () => {
      done += 1;
      if (done >= 4) {
        this.photos.resolveMissing(
          [...this.mediaDivRows(), ...this.mediaP4pRows(), ...this.metaDivRows(), ...this.metaP4pRows()]
            .map((r) => ({ name: r.athleteName, photoUrl: r.athletePhotoUrl })),
        );
        this.loading.set(false);
        if (autoSyncIfMissing && (this.mediaP4pRows().length === 0 || this.metaDivRows().length === 0)) {
          this.syncFromUfc();
        }
      }
    };

    this.api.rankings({ type: 'DIVISION', source: 'MEDIA', size: 250, sort: 'position', dir: 'asc' }).subscribe({
      next: (r: any) => { this.mediaDivRows.set(r?.data || []); finish(); },
      error: () => finish(),
    });
    this.api.rankings({ type: 'POUND_FOR_POUND', source: 'MEDIA', size: 60, sort: 'position', dir: 'asc' }).subscribe({
      next: (r: any) => { this.mediaP4pRows.set(r?.data || []); finish(); },
      error: () => finish(),
    });
    this.api.rankings({ type: 'DIVISION', source: 'META', size: 250, sort: 'position', dir: 'asc' }).subscribe({
      next: (r: any) => { this.metaDivRows.set(r?.data || []); finish(); },
      error: () => finish(),
    });
    this.api.rankings({ type: 'POUND_FOR_POUND', source: 'META', size: 60, sort: 'position', dir: 'asc' }).subscribe({
      next: (r: any) => { this.metaP4pRows.set(r?.data || []); finish(); },
      error: () => finish(),
    });
  }

  syncFromUfc(): void {
    if (this.syncing()) return;
    this.syncing.set(true);
    this.syncMsg.set('');
    this.api.syncRankings().subscribe({
      next: (r: any) => {
        const d = r?.data || r || {};
        this.syncMsg.set(
          this.i18n.lang() === 'en'
            ? `Synced Media (${d.divisionEntries ?? 0} div / ${d.p4pEntries ?? 0} P4P) + Meta (${d.metaDivisionEntries ?? 0} div / ${d.metaP4pEntries ?? 0} P4P)`
            : `Sincronizado: Mídia (${d.divisionEntries ?? 0} cat / ${d.p4pEntries ?? 0} P4P) + Meta (${d.metaDivisionEntries ?? 0} cat / ${d.metaP4pEntries ?? 0} P4P)`,
        );
        this.syncing.set(false);
        this.loadRankings(false);
      },
      error: () => {
        this.syncMsg.set(this.i18n.lang() === 'en' ? 'Failed to sync rankings.' : 'Erro ao sincronizar rankings.');
        this.syncing.set(false);
      },
    });
  }

  activeDivisionRows = computed(() => (this.sourceTab() === 'MEDIA' ? this.mediaDivRows() : this.metaDivRows()));
  activeP4pRows = computed(() => (this.sourceTab() === 'MEDIA' ? this.mediaP4pRows() : this.metaP4pRows()));

  divisionNames = computed(() => {
    const set = new Set<string>();
    for (const r of this.activeDivisionRows()) {
      if (r.division) set.add(r.division);
    }
    return Array.from(set);
  });

  private metaDivMap = computed(() => {
    const m = new Map<string, number>();
    for (const r of this.metaDivRows()) {
      if (r.athletePublicId && !m.has(r.athletePublicId)) m.set(r.athletePublicId, r.position);
    }
    return m;
  });

  private mediaDivMap = computed(() => {
    const m = new Map<string, RankingRow>();
    for (const r of this.mediaDivRows()) {
      if (r.athletePublicId && !m.has(r.athletePublicId)) m.set(r.athletePublicId, r);
    }
    return m;
  });

  filteredDivisions = computed(() => {
    const q = this.query().trim().toLowerCase();
    const divFilter = this.selectedDiv();
    const groups = new Map<string, RankingRow[]>();

    for (const r of this.activeDivisionRows()) {
      const div = r.division || 'Other';
      if (divFilter !== 'ALL' && div !== divFilter) continue;
      if (q) {
        const hay = `${r.athleteName || ''} ${r.athleteNickname || ''} ${div}`.toLowerCase();
        if (!hay.includes(q)) continue;
      }
      const list = groups.get(div) || [];
      list.push(r);
      groups.set(div, list);
    }

    return Array.from(groups.entries()).map(([division, rows]) => ({
      division,
      rows: [...rows].sort((a, b) => (a.position ?? 99) - (b.position ?? 99)),
    }));
  });

  filteredP4pGroups = computed(() => {
    const q = this.query().trim().toLowerCase();
    const groups = new Map<string, RankingRow[]>();

    for (const r of this.activeP4pRows()) {
      const div = r.division || 'Pound-for-Pound';
      if (q) {
        const hay = `${r.athleteName || ''} ${r.athleteNickname || ''} ${div}`.toLowerCase();
        if (!hay.includes(q)) continue;
      }
      const list = groups.get(div) || [];
      list.push(r);
      groups.set(div, list);
    }

    return Array.from(groups.entries()).map(([division, rows]) => ({
      division,
      rows: [...rows].sort((a, b) => (a.position ?? 99) - (b.position ?? 99)),
    }));
  });

  crossBadgeFor(athletePublicId: string): string | null {
    if (this.sourceTab() === 'MEDIA') {
      const meta = this.metaDivRows().find((r) => r.athletePublicId === athletePublicId);
      if (!meta) return null;
      return meta.champion || meta.position === 0 ? 'Meta C' : `Meta #${meta.position}`;
    }
    const media = this.mediaDivMap().get(athletePublicId);
    if (!media) return null;
    return media.champion || media.position === 0 ? 'Mídia C' : `Mídia #${media.position}`;
  }

  divisionBadgeFor(athletePublicId: string): string | null {
    const row = this.activeDivisionRows().find((r) => r.athletePublicId === athletePublicId);
    if (!row) return null;
    const pos = (row.champion || row.position === 0) ? 'C' : `#${row.position}`;
    return `${pos} · ${row.division}`;
  }

  flagUrl(nat?: string): string | null {
    return this.flags.resolve(nat).flagUrl;
  }

  photo(row: RankingRow): string {
    return this.photos.photo(row.athletePhotoUrl, row.athleteName);
  }

  onImgError(ev: Event): void {
    this.photos.onImgError(ev);
  }
}
