import { Component, OnDestroy, OnInit, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { Athlete, UfcApiService } from '../../core/services/ufc-api.service';
import { CardPosterPdfService } from '../../core/services/card-poster-pdf.service';
import { CountryFlagService } from '../../core/services/country-flag.service';
import { I18nService } from '../../core/services/i18n.service';

export interface DraftFight {
  tempId: string;
  boutType: 'MAIN_EVENT' | 'CO_MAIN_EVENT' | 'MAIN_CARD' | 'PRELIMS' | 'EARLY_PRELIMS';
  scheduledRounds: number;
  division: string;
  titleFight: boolean;
  interimTitle: boolean;
  fightStatus: 'CONFIRMED' | 'RUMORED' | 'SPECULATED' | 'DREAM';
  isBackup: boolean;
  backupPriority: 'HIGH' | 'MEDIUM' | 'LOW';
  fighterA: Athlete;
  fighterB: Athlete;
}

@Component({
  selector: 'app-card-creator-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './card-creator.page.html',
  styleUrl: './card-creator.page.scss',
})
export class CardCreatorPage implements OnInit, OnDestroy {
  // Focused stage & single-page vertical navigation
  activeSection = signal<number>(2); // start on Montar Card so fighters & card are immediately actionable
  viewMode = signal<'focused' | 'all'>('focused');
  analysisTab = signal<'report' | 'matchmaking' | 'suggestions' | 'fight'>('report');

  // Event metadata (RF-01..RF-03)
  editingCardId = signal<string | null>(null);
  currentVersion = signal<number | null>(null);
  eventName = signal('UFC Fight Lab 336');
  eventType = signal<'NUMERADO' | 'FIGHT_NIGHT'>('NUMERADO');
  eventDate = signal(new Date().toISOString().slice(0, 10));
  eventCountry = signal('Estados Unidos');
  eventCity = signal('Las Vegas');
  eventNotes = signal('');
  selectedArenaId = signal('');

  arenas = signal<any[]>([]);
  selectedArenaHistory = signal<any>(null);
  showNewArena = signal(false);
  newArena = signal({ name: '', city: '', country: '', capacity: 18000, structure: 'Arena indoor multiuso', ufcEventsCount: 0 });

  // Fighter search & matchup builder (RF-04..RF-08)
  divisions = signal<any[]>([]);
  filterQuery = signal('');
  filterDivision = signal('');
  filterStatus = signal('');
  filterNationality = signal('');
  filterChampionOnly = signal(false);
  nationalities = signal<string[]>([]);
  athletes = signal<Athlete[]>([]);
  fighterA = signal<Athlete | null>(null);
  fighterB = signal<Athlete | null>(null);
  recentFightsA = signal<any[]>([]);
  recentFightsB = signal<any[]>([]);

  draftBoutType = signal<DraftFight['boutType']>('MAIN_EVENT');
  draftRounds = signal<number>(5);
  draftTitleFight = signal<boolean>(false);
  draftInterimTitle = signal<boolean>(false);
  draftFightStatus = signal<DraftFight['fightStatus']>('CONFIRMED');
  draftIsBackup = signal<boolean>(false);
  draftBackupPriority = signal<DraftFight['backupPriority']>('MEDIUM');

  fights = signal<DraftFight[]>([]);
  editingFightTempId = signal<string | null>(null);
  cardStatusFilter = signal<string>('ALL');
  dragIndex = signal<number | null>(null);

  filteredFights = computed(() => {
    const f = this.cardStatusFilter();
    const list = this.sortFightsHierarchically(this.fights());
    return f === 'ALL' ? list : list.filter((item) => item.fightStatus === f);
  });

  mainCardFights = computed(() =>
    this.filteredFights().filter((f) => ['MAIN_EVENT', 'CO_MAIN_EVENT', 'MAIN_CARD'].includes(f.boutType)),
  );
  prelimsFights = computed(() => this.filteredFights().filter((f) => f.boutType === 'PRELIMS'));
  earlyPrelimsFights = computed(() => this.filteredFights().filter((f) => f.boutType === 'EARLY_PRELIMS'));
  selectedValenceFightId = signal<string>('');

  // Explorer, Comparator & Evolution (RF-09..RF-16)
  inspectedAthlete = signal<Athlete | null>(null);
  inspectedValences = signal<any>(null);
  inspectedStats = signal<any>(null);
  inspectedEvolution = signal<any>(null);
  comparison = signal<any>(null);

  // Analyses & Matchmaking (RF-17..RF-21, RF-25..RF-27)
  cardReport = signal<any>(null);
  cardSuggestions = signal<any[]>([]);
  matchmakingTarget = signal<Athlete | null>(null);
  matchmakingSuggestions = signal<any[]>([]);
  fightAnalysisPreview = signal<any>(null);

  // Monte Carlo Simulator (RF-22..RF-24)
  simSeed = signal<number>(20261213);
  simIterations = signal<number>(1000);
  simJob = signal<any>(null);
  singleFightSim = signal<any>(null);
  private simPollTimer: any = null;

  // Saved Cards & Versions (RF-28..RF-31)
  savedCards = signal<any[]>([]);
  versions = signal<any[]>([]);
  compareFrom = signal<number>(1);
  compareTo = signal<number>(1);
  versionDiff = signal<any>(null);

  // UI feedback
  busy = signal(false);
  banner = signal('');
  errorBanner = signal('');

  p4pRanks = signal<Record<string, number>>({});

  constructor(
    private api: UfcApiService,
    private posterPdf: CardPosterPdfService,
    private route: ActivatedRoute,
    public i18n: I18nService,
    private flags: CountryFlagService,
  ) {}

  ngOnInit(): void {
    this.loadCatalogs();
    this.loadSavedCards();
    const cardId = this.route.snapshot.queryParamMap.get('cardId');
    if (cardId) this.openSavedCard(cardId);
  }

  ngOnDestroy(): void {
    this.stopSimPolling();
  }

  isSectionVisible(num: number): boolean {
    return this.viewMode() === 'all' || this.activeSection() === num;
  }

  selectSection(num: number, domId?: string): void {
    this.activeSection.set(num);
    if (this.viewMode() === 'all' && domId) {
      setTimeout(() => document.getElementById(domId)?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 30);
    }
  }

  private loadCatalogs(): void {
    this.api.arenas({ size: 100, sort: 'name', dir: 'asc' }).subscribe({
      next: (r: any) => {
        const list = r?.data || [];
        this.arenas.set(list);
        if (list.length && !this.selectedArenaId()) {
          this.onArenaChange(list[0].publicId);
        }
      },
    });
    this.api.divisions().subscribe({ next: (r: any) => this.divisions.set(r?.data || []) });
    this.api.nationalities().subscribe({ next: (r: any) => this.nationalities.set((r?.data || []).filter((x: any) => !!x)) });
    this.api.rankings({ type: 'DIVISION', source: 'META', size: 250 }).subscribe({
      next: (r: any) => {
        const map: Record<string, number> = {};
        for (const row of (r?.data || [])) {
          if (row.athletePublicId && row.position != null && row.position > 0) {
            map[row.athletePublicId] = row.position;
          }
        }
        this.p4pRanks.set(map);
      },
    });
    this.searchAthletes();
  }

  searchAthletes(): void {
    this.api
      .athletes({
        q: this.filterQuery(),
        division: this.filterDivision(),
        status: this.filterStatus(),
        nationality: this.filterNationality(),
        champion: this.filterChampionOnly() ? true : undefined,
        size: 60,
        sort: 'rankingPosition',
        dir: 'asc',
      })
      .subscribe({
        next: (r: any) => this.athletes.set(r?.data || []),
        error: () => this.errorBanner.set('Falha ao buscar atletas na API (:8080).'),
      });
  }

  nationalityOptions(): string[] {
    const fromApi = this.nationalities();
    if (fromApi.length) return fromApi;
    const seen = new Set<string>();
    for (const a of this.athletes()) {
      const n = (a.nationality || '').trim();
      if (n) seen.add(n);
    }
    return Array.from(seen).sort((a, b) => a.localeCompare(b));
  }

  onArenaChange(publicId: string): void {
    this.selectedArenaId.set(publicId);
    const found = this.arenas().find((a) => a.publicId === publicId);
    if (found) {
      if (found.country) this.eventCountry.set(found.country);
      if (found.city) this.eventCity.set(found.city);
    }
    if (!publicId) {
      this.selectedArenaHistory.set(null);
      return;
    }
    this.api.arenaHistory(publicId).subscribe({
      next: (r: any) => this.selectedArenaHistory.set(r?.data || null),
      error: () => this.selectedArenaHistory.set(null),
    });
  }

  submitNewArena(): void {
    const a = this.newArena();
    if (!a.name.trim()) return;
    this.api.createArena(a).subscribe({
      next: (r: any) => {
        const created = r?.data;
        if (created) {
          this.arenas.update((list) => [created, ...list]);
          this.onArenaChange(created.publicId);
          this.showNewArena.set(false);
          this.flashBanner(`Arena "${created.name}" cadastrada.`);
        }
      },
      error: (e: any) => this.errorBanner.set(e?.error?.message || 'Erro ao cadastrar arena.'),
    });
  }

  pickCorner(corner: 'A' | 'B', athlete: Athlete): void {
    if (corner === 'A') {
      this.fighterA.set(athlete);
      this.api.fights(athlete.publicId, { limit: 5 }).subscribe({ next: (r: any) => this.recentFightsA.set(r?.data || []) });
    } else {
      this.fighterB.set(athlete);
      this.api.fights(athlete.publicId, { limit: 5 }).subscribe({ next: (r: any) => this.recentFightsB.set(r?.data || []) });
    }
    this.inspectAthlete(athlete);
    if (this.fighterA() && this.fighterB() && this.fighterA()!.publicId !== this.fighterB()!.publicId) {
      this.runComparison();
    }
  }

  inspectAthlete(athlete: Athlete): void {
    this.inspectedAthlete.set(athlete);
    this.matchmakingTarget.set(athlete);
    this.api.valences(athlete.publicId).subscribe({ next: (r: any) => this.inspectedValences.set(r?.data || null) });
    this.api.stats(athlete.publicId).subscribe({ next: (r: any) => this.inspectedStats.set(r?.data || null) });
    this.api.evolution(athlete.publicId).subscribe({ next: (r: any) => this.inspectedEvolution.set(r?.data || null) });
    this.api.matchmakingSuggestions(athlete.publicId, 8).subscribe({ next: (r: any) => this.matchmakingSuggestions.set(r?.data || []) });
  }

  loadMatchmakingFor(athlete: Athlete): void {
    this.matchmakingTarget.set(athlete);
    this.api.matchmakingSuggestions(athlete.publicId, 8).subscribe({
      next: (r: any) => this.matchmakingSuggestions.set(r?.data || []),
    });
  }

  pairWithSuggestedOpponent(opponentPublicId: string): void {
    const base = this.matchmakingTarget() || this.fighterA();
    if (base) this.pickCorner('A', base);
    this.api.athlete(opponentPublicId).subscribe({
      next: (r: any) => {
        if (r?.data) {
          this.pickCorner('B', r.data);
          this.selectSection(2, 'sec-card');
          this.flashBanner(`Matchup carregado: ${base?.name ?? 'Corner A'} vs ${r.data.name}.`);
        }
      },
    });
  }

  runComparison(): void {
    const a = this.fighterA();
    const b = this.fighterB();
    if (!a || !b || a.publicId === b.publicId) return;
    this.api.compareAthletes(a.publicId, b.publicId).subscribe({
      next: (r: any) => this.comparison.set(r?.data || null),
    });
    this.api.analyzeFight({ fighterAPublicId: a.publicId, fighterBPublicId: b.publicId, titleFight: this.draftTitleFight() }).subscribe({
      next: (r: any) => this.fightAnalysisPreview.set(r?.data || null),
    });
  }

  addFightToCard(): void {
    this.errorBanner.set('');
    const a = this.fighterA();
    const b = this.fighterB();
    if (!a || !b) {
      this.errorBanner.set('Selecione os dois lutadores (Corner A e Corner B).');
      return;
    }
    if (a.publicId === b.publicId) {
      this.errorBanner.set('Uma luta deve ter dois lutadores diferentes.');
      return;
    }
    const editingId = this.editingFightTempId();
    const fight: DraftFight = {
      tempId: editingId || ('tmp_' + Math.random().toString(36).slice(2, 9)),
      boutType: this.draftBoutType(),
      scheduledRounds: this.draftRounds(),
      division: a.division || b.division || 'Catchweight',
      titleFight: this.draftTitleFight(),
      interimTitle: this.draftInterimTitle(),
      fightStatus: this.draftFightStatus(),
      isBackup: this.draftIsBackup(),
      backupPriority: this.draftBackupPriority(),
      fighterA: a,
      fighterB: b,
    };
    if (editingId) {
      this.fights.update((list) =>
        this.sortFightsHierarchically(list.map((item) => (item.tempId === editingId ? fight : item))),
      );
      this.editingFightTempId.set(null);
      this.flashBanner(`Luta atualizada: ${a.name} vs ${b.name}.`);
    } else {
      this.fights.update((list) => this.sortFightsHierarchically([...list, fight]));
      this.flashBanner(`Luta adicionada ao card: ${a.name} vs ${b.name}.`);
    }
  }

  editFight(f: DraftFight): void {
    this.errorBanner.set('');
    this.editingFightTempId.set(f.tempId);
    this.draftBoutType.set(f.boutType);
    this.draftRounds.set(f.scheduledRounds);
    this.draftTitleFight.set(!!f.titleFight);
    this.draftInterimTitle.set(!!f.interimTitle);
    this.draftFightStatus.set(f.fightStatus);
    this.draftIsBackup.set(!!f.isBackup);
    this.draftBackupPriority.set(f.backupPriority || 'MEDIUM');
    this.pickCorner('A', f.fighterA);
    this.pickCorner('B', f.fighterB);
    this.flashBanner(`Editando luta: ${f.fighterA.name} vs ${f.fighterB.name}.`);
  }

  cancelEditFight(): void {
    this.editingFightTempId.set(null);
  }

  removeFightById(tempId: string): void {
    if (this.editingFightTempId() === tempId) {
      this.editingFightTempId.set(null);
    }
    this.fights.update((list) => list.filter((item) => item.tempId !== tempId));
  }

  moveFightById(tempId: string, delta: number): void {
    const list = this.sortFightsHierarchically(this.fights());
    const idx = list.findIndex((f) => f.tempId === tempId);
    const target = idx + delta;
    if (idx < 0 || target < 0 || target >= list.length) return;
    if (this.segmentOf(list[idx].boutType) !== this.segmentOf(list[target].boutType)) return;
    const [item] = list.splice(idx, 1);
    list.splice(target, 0, item);
    this.fights.set(this.sortFightsHierarchically(list));
  }

  selectCardFightForComparison(tempId: string): void {
    this.selectedValenceFightId.set(tempId);
    const found = this.fights().find((f) => f.tempId === tempId);
    if (!found) return;
    this.fighterA.set(found.fighterA);
    this.fighterB.set(found.fighterB);
    this.inspectAthlete(found.fighterA);
    this.runComparison();
  }

  mediaRank(a: Athlete | null | undefined): number | null {
    if (!a) return null;
    if (a.champion) return 0;
    return a.rankingPosition != null && a.rankingPosition > 0 ? a.rankingPosition : null;
  }

  metaRank(a: Athlete | null | undefined): number | null {
    if (!a) return null;
    const p4p = this.p4pRanks()[a.publicId];
    return p4p != null && p4p > 0 ? p4p : null;
  }

  generatePosterPdf(): void {
    if (!this.fights().length) {
      this.errorBanner.set('Adicione ao menos uma luta ao card antes de gerar o PDF.');
      return;
    }
    const fights = this.applyCardNormalization();
    const arena = this.arenas().find((a) => a.publicId === this.selectedArenaId());
    this.posterPdf.openPosterPdf({
      name: this.eventName(),
      type: this.eventType(),
      eventDate: this.eventDate(),
      city: this.eventCity(),
      country: this.eventCountry(),
      arenaName: arena?.name,
      fights: fights.map((f) => ({
        ...f,
        fighterA: {
          ...f.fighterA,
          mediaRank: this.mediaRank(f.fighterA),
          metaRank: this.metaRank(f.fighterA),
        },
        fighterB: {
          ...f.fighterB,
          mediaRank: this.mediaRank(f.fighterB),
          metaRank: this.metaRank(f.fighterB),
        },
      })),
    }, this.i18n.lang());
  }

  private segmentOf(boutType: DraftFight['boutType']): string {
    if (boutType === 'PRELIMS') return 'PRELIMS';
    if (boutType === 'EARLY_PRELIMS') return 'EARLY_PRELIMS';
    return 'MAIN';
  }

  private sortFightsHierarchically(list: DraftFight[]): DraftFight[] {
    const rank: Record<string, number> = {
      MAIN_EVENT: 0,
      CO_MAIN_EVENT: 1,
      MAIN_CARD: 2,
      PRELIMS: 3,
      EARLY_PRELIMS: 4,
    };
    return [...list].sort((a, b) => (rank[a.boutType] ?? 9) - (rank[b.boutType] ?? 9));
  }

  /** Garante que o card tenha Early Prelims: se não houver, move as 4 últimas lutas (do fim do card) para Early Prelims. */
  private ensureEarlyPrelims(list: DraftFight[]): DraftFight[] {
    const sorted = this.sortFightsHierarchically(list);
    if (!sorted.length) return sorted;
    if (sorted.some((f) => f.boutType === 'EARLY_PRELIMS')) return sorted;
    const count = Math.min(4, sorted.length);
    const cut = sorted.length - count;
    return this.sortFightsHierarchically(
      sorted.map((f, idx) => (idx >= cut ? { ...f, boutType: 'EARLY_PRELIMS' as const } : f)),
    );
  }

  private applyCardNormalization(options?: { silent?: boolean }): DraftFight[] {
    const before = this.sortFightsHierarchically(this.fights());
    const normalized = this.ensureEarlyPrelims(before);
    const changed = normalized.length === before.length && normalized.some((f, i) => f.boutType !== before[i]?.boutType || f.tempId !== before[i]?.tempId);
    if (changed) {
      this.fights.set(normalized);
      if (!options?.silent) {
        this.flashBanner('Card ajustado automaticamente: as últimas 4 lutas foram movidas para Early Prelims.');
      }
    } else if (normalized !== before) {
      // keep sorted form
      this.fights.set(normalized);
    }
    return normalized;
  }

  methodBars(dist: Record<string, number> | undefined, iterations: number): Array<{ label: string; count: number; pct: number }> {
    if (!dist || !iterations) return [];
    return [
      { label: 'KO / TKO', count: dist['KO_TKO'] ?? 0, pct: Math.round(((dist['KO_TKO'] ?? 0) * 1000) / iterations) / 10 },
      { label: 'Finaliza��o', count: dist['SUBMISSION'] ?? 0, pct: Math.round(((dist['SUBMISSION'] ?? 0) * 1000) / iterations) / 10 },
      { label: 'Decis�o', count: dist['DECISION'] ?? 0, pct: Math.round(((dist['DECISION'] ?? 0) * 1000) / iterations) / 10 },
    ];
  }

  roundBars(dist: Record<string, number> | undefined, iterations: number): Array<{ round: string; count: number; pct: number }> {
    if (!dist || !iterations) return [];
    return Object.entries(dist).map(([round, count]) => ({
      round,
      count,
      pct: Math.round((count * 1000) / iterations) / 10,
    }));
  }

  declaredWinner(sim: any): { name: string; prob: number; photoUrl: string } {
    const aWins = (sim?.probabilityA ?? 0) >= (sim?.probabilityB ?? 0);
    const id = aWins ? sim?.fighterAPublicId : sim?.fighterBPublicId;
    const found = this.fights().flatMap((f) => [f.fighterA, f.fighterB]).find((x) => x.publicId === id)
      || (this.fighterA()?.publicId === id ? this.fighterA() : this.fighterB());
    return {
      name: aWins ? (sim?.fighterAName || '-') : (sim?.fighterBName || '-'),
      prob: aWins ? (sim?.probabilityA ?? 0) : (sim?.probabilityB ?? 0),
      photoUrl: this.photo(found),
    };
  }

  fighterPhotoById(publicId: string): string {
    const found = this.fights().flatMap((f) => [f.fighterA, f.fighterB]).find((x) => x?.publicId === publicId)
      || (this.fighterA()?.publicId === publicId ? this.fighterA() : null)
      || (this.fighterB()?.publicId === publicId ? this.fighterB() : null);
    return this.photo(found);
  }

  removeFight(index: number): void {
    this.fights.update((list) => list.filter((_, i) => i !== index));
  }

  moveFight(index: number, delta: number): void {
    const target = index + delta;
    const list = [...this.fights()];
    if (target < 0 || target >= list.length) return;
    const [item] = list.splice(index, 1);
    list.splice(target, 0, item);
    this.fights.set(list);
  }

  onDragStart(index: number): void {
    this.dragIndex.set(index);
  }

  onDrop(targetIndex: number): void {
    const from = this.dragIndex();
    this.dragIndex.set(null);
    if (from === null || from === targetIndex) return;
    const list = [...this.fights()];
    const [moved] = list.splice(from, 1);
    list.splice(targetIndex, 0, moved);
    this.fights.set(list);
  }

  saveCard(afterSave?: (cardId: string) => void): void {
    this.errorBanner.set('');
    if (!this.eventName().trim()) {
      this.errorBanner.set('Informe o nome do evento.');
      return;
    }
    const fights = this.applyCardNormalization();
    const payload = {
      name: this.eventName().trim(),
      type: this.eventType(),
      eventDate: this.eventDate() || null,
      country: this.eventCountry() || null,
      city: this.eventCity() || null,
      arenaPublicId: this.selectedArenaId() || null,
      notes: this.eventNotes() || null,
      fights: fights.map((f, idx) => ({
        boutType: f.boutType,
        orderIndex: idx + 1,
        scheduledRounds: f.scheduledRounds,
        fighterAPublicId: f.fighterA.publicId,
        fighterBPublicId: f.fighterB.publicId,
        division: f.division,
        titleFight: f.titleFight,
        interimTitle: f.interimTitle,
        fightStatus: f.fightStatus,
        isBackup: f.isBackup,
        backupPriority: f.isBackup ? f.backupPriority : null,
      })),
    };

    this.busy.set(true);
    const id = this.editingCardId();
    const req$ = id ? this.api.updateEventCard(id, payload) : this.api.createEventCard(payload);
    req$.subscribe({
      next: (r: any) => {
        const saved = r?.data;
        this.busy.set(false);
        if (saved) {
          this.editingCardId.set(saved.publicId);
          this.currentVersion.set(saved.version);
          this.flashBanner(this.i18n.lang() === 'en' ? 'Changes saved.' : 'Altera��o salva com sucesso.');
          this.loadSavedCards();
          this.loadVersions(saved.publicId);
          if (afterSave) afterSave(saved.publicId);
        }
      },
      error: (e: any) => {
        this.busy.set(false);
        this.errorBanner.set(e?.error?.message || 'Erro ao salvar card.');
      },
    });
  }

  analyzeFullCard(): void {
    if (!this.fights().length) {
      this.errorBanner.set('Adicione ao menos uma luta ao card antes de analisar.');
      return;
    }
    const run = (cardId: string) => {
      this.busy.set(true);
      this.api.analyzeCard(cardId).subscribe({
        next: (r: any) => {
          this.cardReport.set(r?.data || null);
          this.analysisTab.set('report');
          this.busy.set(false);
        },
        error: () => this.busy.set(false),
      });
      this.api.cardSuggestions(cardId, 6).subscribe({
        next: (r: any) => this.cardSuggestions.set(r?.data || []),
      });
    };
    this.saveCard(run);
  }

  addSuggestedFight(s: any): void {
    this.api.athlete(s.fighterAPublicId).subscribe({
      next: (ra: any) => {
        this.api.athlete(s.fighterBPublicId).subscribe({
          next: (rb: any) => {
            const a = ra?.data;
            const b = rb?.data;
            if (!a || !b) return;
            this.fights.update((list) => [
              ...list,
              {
                tempId: 'tmp_' + Math.random().toString(36).slice(2, 9),
                boutType: 'MAIN_CARD',
                scheduledRounds: 3,
                division: s.division || a.division || 'Catchweight',
                titleFight: false,
                interimTitle: false,
                fightStatus: 'SPECULATED',
                isBackup: false,
                backupPriority: 'MEDIUM',
                fighterA: a,
                fighterB: b,
              },
            ]);
            this.flashBanner(`Sugest�o adicionada: ${a.name} vs ${b.name}.`);
          },
        });
      },
    });
  }

  simulateCurrentMatchup(): void {
    const a = this.fighterA();
    const b = this.fighterB();
    if (!a || !b || a.publicId === b.publicId) {
      this.errorBanner.set('Selecione Corner A e Corner B na aba Montar Card.');
      return;
    }
    this.api
      .simulateFight({
        fighterAPublicId: a.publicId,
        fighterBPublicId: b.publicId,
        scheduledRounds: this.draftRounds(),
        iterations: this.simIterations(),
        seed: this.simSeed(),
      })
      .subscribe({
        next: (r: any) => this.singleFightSim.set(r?.data || null),
      });
  }

  simulateFullCard(): void {
    if (!this.fights().length) {
      this.errorBanner.set('Adicione ao menos uma luta antes de simular o card.');
      return;
    }
    this.applyCardNormalization();
    this.saveCard((cardId) => {
      this.stopSimPolling();
      this.api.startCardSimulation(cardId, this.simIterations(), this.simSeed()).subscribe({
        next: (r: any) => {
          const job = r?.data;
          this.simJob.set(job);
          if (job?.jobId) {
            this.simPollTimer = setInterval(() => {
              this.api.simulationJob(job.jobId).subscribe({
                next: (jr: any) => {
                  const j = jr?.data;
                  this.simJob.set(j);
                  if (j?.status === 'COMPLETED' || j?.status === 'FAILED') {
                    this.stopSimPolling();
                  }
                },
              });
            }, 350);
          }
        },
      });
    });
  }

  private stopSimPolling(): void {
    if (this.simPollTimer) {
      clearInterval(this.simPollTimer);
      this.simPollTimer = null;
    }
  }

  loadSavedCards(): void {
    this.api.eventCards({ size: 25, sort: 'updatedAt', dir: 'desc' }).subscribe({
      next: (r: any) => this.savedCards.set(r?.data || []),
    });
  }

  openSavedCard(cardPublicId: string): void {
    this.api.eventCard(cardPublicId).subscribe({
      next: (r: any) => {
        const c = r?.data;
        if (!c) return;
        this.editingCardId.set(c.publicId);
        this.currentVersion.set(c.version);
        this.eventName.set(c.name || '');
        this.eventType.set(c.type || 'NUMERADO');
        this.eventDate.set(c.eventDate || '');
        this.eventCountry.set(c.country || '');
        this.eventCity.set(c.city || '');
        this.eventNotes.set(c.notes || '');
        if (c.arenaPublicId) this.onArenaChange(c.arenaPublicId);
        this.fights.set(
          (c.fights || []).map((f: any) => ({
            tempId: f.publicId,
            boutType: f.boutType || 'MAIN_CARD',
            scheduledRounds: f.scheduledRounds || 3,
            division: f.division || f.fighterA?.division || 'Catchweight',
            titleFight: Boolean(f.titleFight),
            interimTitle: Boolean(f.interimTitle),
            fightStatus: f.fightStatus || 'CONFIRMED',
            isBackup: Boolean(f.isBackup),
            backupPriority: f.backupPriority || 'MEDIUM',
            fighterA: f.fighterA,
            fighterB: f.fighterB,
          })),
        );
        this.loadVersions(c.publicId);
        this.flashBanner(`Card "${c.name}" carregado.`);
        this.selectSection(2, 'sec-card');
      },
    });
  }

  newBlankCard(): void {
    this.editingCardId.set(null);
    this.currentVersion.set(null);
    this.eventName.set('Novo Evento UFC');
    this.fights.set([]);
    this.cardReport.set(null);
    this.simJob.set(null);
    this.versions.set([]);
    this.versionDiff.set(null);
  }

  deleteSavedCard(cardPublicId: string): void {
    this.api.deleteEventCard(cardPublicId).subscribe({
      next: () => {
        if (this.editingCardId() === cardPublicId) this.newBlankCard();
        this.loadSavedCards();
      },
    });
  }

  loadVersions(cardId: string): void {
    this.api.cardVersions(cardId).subscribe({
      next: (r: any) => {
        const list = r?.data || [];
        this.versions.set(list);
        if (list.length >= 2) {
          this.compareFrom.set(list[list.length - 1].versionNumber);
          this.compareTo.set(list[0].versionNumber);
        }
      },
    });
  }

  compareSelectedVersions(): void {
    const id = this.editingCardId();
    if (!id) return;
    this.api.compareCardVersions(id, this.compareFrom(), this.compareTo()).subscribe({
      next: (r: any) => this.versionDiff.set(r?.data || null),
    });
  }

  valenceList(v: any): Array<{ label: string; value: number | null }> {
    if (!v) return [];
    return [
      { label: 'Boxe', value: v.boxing },
      { label: 'Muay Thai', value: v.muayThai },
      { label: 'Wrestling', value: v.wrestling },
      { label: 'Jiu-Jitsu', value: v.jiuJitsu },
      { label: 'Def. Quedas', value: v.takedownDefense },
      { label: 'Resist�ncia', value: v.stamina },
      { label: 'Def. Golpes', value: v.strikingDefense },
      { label: 'Poder KO', value: v.knockoutPower },
    ];
  }

  criteriaList(criteriaMap: any): Array<{ label: string; weight: number; score: number }> {
    if (!criteriaMap) return [];
    return Object.values(criteriaMap);
  }

  boutLabel(b: string): string {
    const m: Record<string, string> = {
      MAIN_EVENT: 'Main Event',
      CO_MAIN_EVENT: 'Co-Main Event',
      MAIN_CARD: 'Main Card',
      PRELIMS: 'Prelims',
      EARLY_PRELIMS: 'Early Prelims',
    };
    return m[b] || b;
  }

  statusBadgeLabel(s: string): string {
    const m: Record<string, string> = {
      CONFIRMED: 'Confirmada',
      RUMORED: 'Rumor',
      SPECULATED: 'Especulada',
      DREAM: 'Dream Matchup',
    };
    return m[s] || s;
  }

  realismLabel(r: string): string {
    const m: Record<string, string> = {
      MUITO_REALISTA: '?? Muito realista',
      REALISTA: '?? Realista',
      POSSIVEL: '?? Poss�vel',
      IMPROVAVEL: '?? Improv�vel',
      MUITO_IMPROVAVEL: '?? Muito improv�vel',
    };
    return m[r] || r;
  }

  flagUrl(nat?: string | null): string | null {
    return this.flags.resolve(nat).flagUrl;
  }

  photo(a: Athlete | null | undefined): string {
    const url = a?.photoUrl;
    if (!url || url.includes('placeholder')) return '/athlete-placeholder.svg';
    if (url.startsWith('/')) return 'http://localhost:8080' + url;
    return url;
  }

  onImgError(e: Event): void {
    const img = e.target as HTMLImageElement;
    if (!img.src.endsWith('/athlete-placeholder.svg')) img.src = '/athlete-placeholder.svg';
  }

  recordText(a: Athlete | null | undefined): string {
    const r = a?.record;
    if (!r) return '-';
    return `${r.wins ?? 0}-${r.losses ?? 0}-${r.draws ?? 0}`;
  }

  private flashBanner(msg: string): void {
    this.banner.set(msg);
    setTimeout(() => {
      if (this.banner() === msg) this.banner.set('');
    }, 4500);
  }
}
