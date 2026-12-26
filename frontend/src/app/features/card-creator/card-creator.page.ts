import { Component, OnDestroy, OnInit, computed, effect, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { Athlete, UfcApiService } from '../../core/services/ufc-api.service';
import { CardPosterPdfService } from '../../core/services/card-poster-pdf.service';
import { CountryFlagService } from '../../core/services/country-flag.service';
import { I18nService } from '../../core/services/i18n.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';
import { FavoritesService } from '../../core/services/favorites.service';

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
  filterStatus = signal('ACTIVE'); // card building counts active fighters only by default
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
  draftSavedAt = signal<string>('');
  lastRemoved = signal<{ fight: DraftFight; index: number } | null>(null);
  private draftReady = false;
  private draftTimer: any = null;

  /** Card validator: 0-100 score with sub-scores, tips and warnings.
   *  Fight Night is judged as Fight Night: no title-fight penalty, smaller
   *  venue expectations, and locality (home crowd, arena size/history) counts. */
  cardScore = computed(() => {
    const list = this.fights();
    if (!list.length) return null;
    const isFightNight = this.eventType() === 'FIGHT_NIGHT';
    const rank = (a: Athlete) => a.champion ? 0 : (a.rankingPosition ?? 99);
    const strength = (a: Athlete) => a.champion ? 100 : a.rankingPosition ? Math.max(40, 100 - a.rankingPosition * 4) : 35;

    const main = list.find((f) => f.boutType === 'MAIN_EVENT') || list[0];
    const mainScore = Math.round((strength(main.fighterA) + strength(main.fighterB)) / 2
      + (main.titleFight ? 10 : 0) + (isFightNight ? 8 : 0));
    const balanceScores = list.map((f) => {
      const diff = Math.abs(rank(f.fighterA) - rank(f.fighterB));
      return diff >= 90 ? 55 : Math.max(20, 100 - diff * 6);
    });
    const balance = Math.round(balanceScores.reduce((a, b) => a + b, 0) / balanceScores.length);
    const divisions = new Set(list.map((f) => f.division).filter(Boolean));
    const variety = Math.min(100, Math.round((divisions.size / Math.min(list.length, 8)) * 100));
    const titles = list.filter((f) => f.titleFight).length;
    // Fight Night: title is a bonus, never a requirement. Numbered: expected.
    const titleScore = isFightNight
      ? Math.min(100, 75 + titles * 25)
      : Math.min(100, titles * 50 + (main.titleFight ? 20 : 0));
    const idealSize = isFightNight ? 12 : 13;
    const sizeScore = list.length >= idealSize ? 100 : list.length >= 10 ? 85 : list.length >= 8 ? 70 : list.length >= 5 ? 50 : 30;
    const minutes = list.reduce((sum, f) => sum + f.scheduledRounds * 5 + 8, 0);

    // --- Locality ---
    const norm = (v: any) => String(v || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
    const country = norm(this.eventCountry());
    const city = norm(this.eventCity());
    const history = this.selectedArenaHistory();
    const capacity = history?.arena?.capacity || 0;
    const arenaEvents = history?.arenaEventsCount || 0;
    const cityEvents = history?.cityEventsCount || 0;
    const fighters = list.flatMap((f) => [f.fighterA, f.fighterB]);
    const homeFighters = fighters.filter((a) => {
      const nat = norm(a.nationality);
      return nat && (country.includes(nat) || nat.includes(country)
        || (country.includes('brasil') && nat.includes('brazil'))
        || (country.includes('estados unidos') && (nat.includes('united states') || nat === 'usa')));
    }).length;
    const homeRatio = fighters.length ? homeFighters / fighters.length : 0;

    let locality = 50;
    if (city.includes('las vegas')) locality += isFightNight ? 5 : 15;      // fight capital
    if (country.includes('brasil')) locality += 10;                          // hot crowd
    if (capacity >= 15000) locality += isFightNight ? 5 : 15;
    else if (capacity >= 8000) locality += 10;
    else if (capacity > 0 && capacity < 4000 && !isFightNight) locality -= 15; // small venue, numbered card
    if (arenaEvents >= 10) locality += 10; else if (arenaEvents >= 3) locality += 5;
    if (cityEvents >= 5) locality += 5;
    locality += Math.round(homeRatio * 30);                                  // home fighters
    if (homeFighters === 0 && !city.includes('las vegas')) locality -= 10;   // nobody local
    locality = Math.max(0, Math.min(100, locality));

    const seen = new Map<string, number>();
    for (const f of list) {
      seen.set(f.fighterA.publicId, (seen.get(f.fighterA.publicId) || 0) + 1);
      seen.set(f.fighterB.publicId, (seen.get(f.fighterB.publicId) || 0) + 1);
    }
    const repeated = [...seen.values()].filter((n) => n > 1).length;
    const inactive = list.filter((f) =>
      [f.fighterA, f.fighterB].some((a) => a.status && a.status !== 'ACTIVE')).length;

    const total = Math.max(0, Math.min(100, Math.round(
      mainScore * 0.27 + balance * 0.22 + variety * 0.13 + titleScore * 0.13
      + sizeScore * 0.12 + locality * 0.13
      - repeated * 8 - inactive * 5)));

    const tips: string[] = [];
    if (isFightNight && titles > 0) tips.push('Fight Night com cinturão — bônus raro, a torcida agradece.');
    if (!isFightNight && titles === 0) tips.push('Card numerado sem luta de cinturão — o público espera pelo menos uma.');
    if (!main.titleFight && mainScore < 80) tips.push('Main event fraco pro padrão do evento — considera um top 5.');
    if (balance < 60) tips.push('Várias lutas desequilibradas no ranking — aproxima os números dos oponentes.');
    if (variety < 60) tips.push('Categorias repetidas demais — varia os pesos.');
    if (list.length < 10) tips.push(`Card com ${list.length} lutas — o padrão é ${idealSize}.`);
    if (homeFighters === 0 && !city.includes('las vegas')) tips.push(`Nenhum lutador de ${this.eventCountry()} no card — a torcida local quer alguém pra torcer.`);
    if (homeRatio >= 0.4) tips.push(`Card com cara de casa: ${homeFighters} lutadores locais.`);
    if (capacity > 0 && capacity < 4000 && !isFightNight) tips.push('Arena pequena pra card numerado — considera uma maior ou vira Fight Night.');
    if (repeated) tips.push(`${repeated} lutador(es) repetido(s) no card.`);
    if (inactive) tips.push(`${inactive} luta(s) com lutador inativo/demitido.`);
    if (!tips.length) tips.push('Card redondo, padrão transmissão.');

    const label = total >= 90 ? (isFightNight ? 'Fight Night histórico' : 'Card de PPV histórico')
      : total >= 75 ? 'Card forte' : total >= 55 ? 'Card sólido' : total >= 35 ? 'Card fraco' : 'Card de treino';
    return {
      total, label, minutes,
      parts: [
        { name: 'Main event', value: Math.min(100, mainScore) },
        { name: 'Equilíbrio', value: balance },
        { name: 'Variedade', value: variety },
        { name: isFightNight ? 'Cinturão (bônus)' : 'Cinturões', value: titleScore },
        { name: 'Localidade', value: locality },
        { name: 'Tamanho', value: sizeScore },
      ],
      tips,
    };
  });

  /** Step 4: detailed per-fight realism + quality, computed locally. */
  fightAnalysis = computed(() => {
    const list = this.sortFightsHierarchically(this.fights());
    const rank = (a: Athlete) => a.champion ? 0 : (a.rankingPosition ?? 99);
    const strength = (a: Athlete) => a.champion ? 100 : a.rankingPosition ? Math.max(40, 100 - a.rankingPosition * 4) : 35;
    const winRate = (a: Athlete) => {
      const r: any = (a as any).record || {};
      const w = r.wins ?? (a as any).wins ?? 0, l = r.losses ?? (a as any).losses ?? 0;
      return w + l > 0 ? w / (w + l) : 0.5;
    };
    return list.map((f, idx) => {
      const a = f.fighterA, b = f.fighterB;
      const factors: { label: string; value: number; note: string }[] = [];

      const rankDiff = Math.abs(rank(a) - rank(b));
      const rankScore = rankDiff >= 90 ? 45 : Math.max(15, 100 - rankDiff * 7);
      factors.push({ label: 'Proximidade no ranking', value: rankScore,
        note: rank(a) === 99 && rank(b) === 99 ? 'Dois não ranqueados'
          : rankDiff <= 2 ? 'Vizinhos de ranking — casamento clássico'
          : rankDiff <= 5 ? 'Distância aceitável' : 'Salto grande de ranking' });

      const sameDivision = !a.division || !b.division || a.division === b.division;
      factors.push({ label: 'Categoria', value: sameDivision ? 100 : 25,
        note: sameDivision ? (f.division || a.division || 'Mesma categoria') : `${a.division} x ${b.division} — catchweight improvável` });

      const inactive = [a, b].filter((x) => x.status && x.status !== 'ACTIVE');
      factors.push({ label: 'Vínculo com o UFC', value: inactive.length ? 10 : 100,
        note: inactive.length ? `${inactive.map((x) => x.name).join(', ')} fora do roster ativo` : 'Ambos ativos no UFC' });

      const ageDiff = a.age && b.age ? Math.abs(a.age - b.age) : 0;
      factors.push({ label: 'Idade', value: ageDiff <= 3 ? 100 : ageDiff <= 6 ? 80 : ageDiff <= 10 ? 55 : 30,
        note: a.age && b.age ? `${a.age} x ${b.age} anos` : 'Idade não informada' });

      const heightDiff = a.heightCm && b.heightCm ? Math.abs(a.heightCm - b.heightCm) : 0;
      const reachDiff = a.reachCm && b.reachCm ? Math.abs(a.reachCm - b.reachCm) : 0;
      const physical = Math.max(30, 100 - heightDiff * 3 - reachDiff * 2);
      factors.push({ label: 'Físico', value: Math.round(physical),
        note: heightDiff || reachDiff ? `Altura Δ${Math.round(heightDiff)}cm · envergadura Δ${Math.round(reachDiff)}cm` : 'Físicos parecidos' });

      const formDiff = Math.abs(winRate(a) - winRate(b));
      factors.push({ label: 'Momento/carreira', value: Math.round(Math.max(30, 100 - formDiff * 140)),
        note: `Aproveitamento ${Math.round(winRate(a) * 100)}% x ${Math.round(winRate(b) * 100)}%` });

      const realism = Math.round(factors.reduce((sum, x) => sum + x.value, 0) / factors.length);
      const quality = Math.max(0, Math.min(100, Math.round(
        (strength(a) + strength(b)) / 2 * 0.55 + rankScore * 0.25
        + (f.titleFight ? 12 : 0) + (f.scheduledRounds === 5 ? 5 : 0))));
      const realismLabel = realism >= 85 ? 'Muito realista' : realism >= 70 ? 'Realista' : realism >= 50 ? 'Pouco provável' : 'Fantasia';
      const qualityLabel = quality >= 85 ? 'Lutaça' : quality >= 70 ? 'Luta boa' : quality >= 50 ? 'Luta ok' : 'Luta fraca';
      const verdict = realism >= 70 && quality >= 70 ? '✅ Casamento que o UFC faria — e seria bom de ver.'
        : realism >= 70 ? '👍 Realista, mas sem grande apelo.'
        : quality >= 70 ? '🔥 Seria lutaça, mas o UFC dificilmente casaria assim.'
        : '⚠ Nem realista, nem atrativa — repensa esse casamento.';
      return { fight: f, order: idx + 1, factors, realism, realismLabel, quality, qualityLabel, verdict };
    });
  });

  cardHealth = computed(() => {
    const list = this.fights();
    const main = list.filter((f) => ['MAIN_EVENT', 'CO_MAIN_EVENT', 'MAIN_CARD'].includes(f.boutType)).length;
    const prelims = list.filter((f) => f.boutType === 'PRELIMS').length;
    const early = list.filter((f) => f.boutType === 'EARLY_PRELIMS').length;
    const titles = list.filter((f) => f.titleFight).length;
    const seen = new Map<string, number>();
    for (const f of list) {
      seen.set(f.fighterA.publicId, (seen.get(f.fighterA.publicId) || 0) + 1);
      seen.set(f.fighterB.publicId, (seen.get(f.fighterB.publicId) || 0) + 1);
    }
    const duplicated = [...seen.values()].filter((n) => n > 1).length;
    const pct = Math.min(100, Math.round(((Math.min(main, 5) / 5) * 0.5 + (Math.min(prelims, 4) / 4) * 0.3 + (Math.min(early, 4) / 4) * 0.2) * 100));
    return { total: list.length, main, prelims, early, titles, duplicated, pct };
  });

  constructor(
    private api: UfcApiService,
    private posterPdf: CardPosterPdfService,
    private route: ActivatedRoute,
    public i18n: I18nService,
    private flags: CountryFlagService,
    private photos: FighterPhotoService,
    public favorites: FavoritesService,
  ) {
    effect(() => {
      const draft = {
        eventName: this.eventName(), eventType: this.eventType(), eventDate: this.eventDate(),
        eventCountry: this.eventCountry(), eventCity: this.eventCity(), eventNotes: this.eventNotes(),
        selectedArenaId: this.selectedArenaId(), fights: this.fights(),
        editingCardId: this.editingCardId(), currentVersion: this.currentVersion(),
      };
      if (!this.draftReady) return;
      clearTimeout(this.draftTimer);
      this.draftTimer = setTimeout(() => {
        try {
          localStorage.setItem('ua-card-creator-draft', JSON.stringify(draft));
          this.draftSavedAt.set(new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }));
        } catch { /* storage unavailable */ }
      }, 600);
    });
  }

  private restoreDraft(): void {
    try {
      const raw = localStorage.getItem('ua-card-creator-draft');
      if (raw) {
        const d = JSON.parse(raw);
        if (d.eventName) this.eventName.set(d.eventName);
        if (d.eventType) this.eventType.set(d.eventType);
        if (d.eventDate) this.eventDate.set(d.eventDate);
        if (d.eventCountry) this.eventCountry.set(d.eventCountry);
        if (d.eventCity) this.eventCity.set(d.eventCity);
        if (d.eventNotes) this.eventNotes.set(d.eventNotes);
        if (d.selectedArenaId) this.selectedArenaId.set(d.selectedArenaId);
        if (d.editingCardId) this.editingCardId.set(d.editingCardId);
        if (d.currentVersion) this.currentVersion.set(d.currentVersion);
        if (Array.isArray(d.fights) && d.fights.length) {
          this.fights.set(d.fights);
          this.flashBanner('Rascunho restaurado automaticamente.');
        }
      }
    } catch { /* ignore corrupt draft */ }
    this.draftReady = true;
  }

  clearDraft(): void {
    try { localStorage.removeItem('ua-card-creator-draft'); } catch { /* ignore */ }
    this.draftSavedAt.set('');
    this.newBlankCard();
  }

  swapCorners(f: DraftFight): void {
    this.fights.update((list) => list.map((item) =>
      item.tempId === f.tempId ? { ...item, fighterA: item.fighterB, fighterB: item.fighterA } : item));
  }

  duplicateFight(f: DraftFight): void {
    const copy: DraftFight = { ...f, tempId: 'tmp_' + Math.random().toString(36).slice(2, 9), boutType: 'MAIN_CARD' };
    this.fights.update((list) => this.sortFightsHierarchically([...list, copy]));
    this.flashBanner('Luta duplicada — edite os lutadores da cópia.');
  }

  undoRemove(): void {
    const removed = this.lastRemoved();
    if (!removed) return;
    this.fights.update((list) => {
      const next = [...list];
      next.splice(Math.min(removed.index, next.length), 0, removed.fight);
      return this.sortFightsHierarchically(next);
    });
    this.lastRemoved.set(null);
  }

  randomMatchup(): void {
    const pool = this.athletes().filter((a) => a.publicId);
    if (pool.length < 2) { this.errorBanner.set('Busque lutadores antes de sortear.'); return; }
    const a = pool[Math.floor(Math.random() * pool.length)];
    const sameDivision = pool.filter((x) => x.publicId !== a.publicId && x.division && x.division === a.division);
    const candidates = sameDivision.length ? sameDivision : pool.filter((x) => x.publicId !== a.publicId);
    const b = candidates[Math.floor(Math.random() * candidates.length)];
    this.pickCorner('A', a);
    this.pickCorner('B', b);
    this.flashBanner(`Sorteio: ${a.name} vs ${b.name}.`);
  }

  ngOnInit(): void {
    this.favorites.load();
    this.loadCatalogs();
    this.loadSavedCards();
    const cardId = this.route.snapshot.queryParamMap.get('cardId');
    if (cardId) { this.draftReady = true; this.openSavedCard(cardId); }
    else this.restoreDraft();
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
        next: (r: any) => { const list = r?.data || []; this.athletes.set(list); this.photos.resolveMissing(list); },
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

  /** Same opponent + same result close in time = one fight, not two. */
  private dedupeRecent(list: any[]): any[] {
    const norm = (v: any) => String(v || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
    const kept: any[] = [];
    for (const f of list) {
      const dup = kept.some((k) => norm(k.opponentName) === norm(f.opponentName) && k.result === f.result
        && (!k.eventDate || !f.eventDate
          || Math.abs(new Date(k.eventDate).getTime() - new Date(f.eventDate).getTime()) <= 120 * 86400000));
      if (!dup) kept.push(f);
      if (kept.length >= 5) break;
    }
    return kept;
  }

  pickCorner(corner: 'A' | 'B', athlete: Athlete): void {
    if (corner === 'A') {
      this.fighterA.set(athlete);
      this.api.fights(athlete.publicId, { limit: 15 }).subscribe({ next: (r: any) => this.recentFightsA.set(this.dedupeRecent(r?.data || [])) });
    } else {
      this.fighterB.set(athlete);
      this.api.fights(athlete.publicId, { limit: 15 }).subscribe({ next: (r: any) => this.recentFightsB.set(this.dedupeRecent(r?.data || [])) });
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
    const idx = this.fights().findIndex((item) => item.tempId === tempId);
    if (idx >= 0) this.lastRemoved.set({ fight: this.fights()[idx], index: idx });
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
      { label: 'Finalização', count: dist['SUBMISSION'] ?? 0, pct: Math.round(((dist['SUBMISSION'] ?? 0) * 1000) / iterations) / 10 },
      { label: 'Decisão', count: dist['DECISION'] ?? 0, pct: Math.round(((dist['DECISION'] ?? 0) * 1000) / iterations) / 10 },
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
    if (this.busy()) return;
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
          this.flashBanner(this.i18n.lang() === 'en' ? 'Changes saved.' : 'Alteração salva com sucesso.');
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
            this.flashBanner(`Sugestão adicionada: ${a.name} vs ${b.name}.`);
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
        this.photos.resolveMissing(this.fights().flatMap((f) => [f.fighterA, f.fighterB]));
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
      { label: 'Resistência', value: v.stamina },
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
      MUITO_REALISTA: '🟢 Muito realista',
      REALISTA: '🟢 Realista',
      POSSIVEL: '🟡 Possível',
      IMPROVAVEL: '🟠 Improvável',
      MUITO_IMPROVAVEL: '🔴 Muito improvável',
    };
    return m[r] || r;
  }

  flagUrl(nat?: string | null): string | null {
    return this.flags.resolve(nat).flagUrl;
  }

  photo(a: Athlete | null | undefined): string {
    return this.photos.photo(a?.photoUrl, a?.name);
  }

  onImgError(e: Event): void {
    this.photos.onImgError(e);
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
