import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { I18nService } from '../../core/services/i18n.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';
import { HttpClient } from '@angular/common/http';

type PickMethod = 'DECISION' | 'KO_TKO' | 'SUBMISSION';
interface PredictionDto {
  publicId?: string | null;
  pickedWinnerPublicId?: string | null;
  pickedWinnerName?: string | null;
  predictedMethod?: PickMethod | null;
  predictedRound?: number | null;
  confidence?: 'LOW'|'MEDIUM'|'HIGH'|null;
  notes?: string | null;
  locked?: boolean;
  lockedAt?: string | null;
  updatedAt?: string | null;
}
interface UpcomingFightDto {
  publicId: string;
  eventPublicId?: string;
  eventName: string;
  eventDate?: string;
  city?: string; country?: string; arenaName?: string;
  fighterAName: string; fighterAPublicId?: string | null; fighterAPhotoUrl?: string | null;
  fighterBName: string; fighterBPublicId?: string | null; fighterBPhotoUrl?: string | null;
  division?: string; scheduledRounds?: number | null; boutOrder?: number | null; titleFight?: boolean;
  sourceName?: string;
  prediction?: PredictionDto | null;
}
interface UpcomingEventDto {
  eventPublicId?: string; eventName: string; eventDate?: string;
  city?: string; country?: string; arenaName?: string; sourceName?: string;
  daysUntil: number; lockedForPredictions: boolean; totalFights: number; predictedFights: number;
  fights: UpcomingFightDto[];
}
interface Draft { winnerId: string; method: PickMethod | ''; round: number | null; confidence: 'LOW'|'MEDIUM'|'HIGH'|''; notes: string; }

@Component({
  selector: 'app-predictions-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './predictions.page.html',
  styleUrl: './predictions.page.scss'
})
export class PredictionsPage implements OnInit {
  loading = signal(true);
  syncing = signal(false);
  savingKey = signal<string | null>(null);
  error = signal('');
  info = signal('');
  events = signal<UpcomingEventDto[]>([]);
  selectedEventId = signal<string>('');
  drafts = signal<Record<string, Draft>>({});
  scoreboard = signal<any>(null);
  tab = signal<'picks' | 'scoreboard'>('picks');

  selectedEvent = computed(() => {
    const id = this.selectedEventId();
    return this.events().find(e => this.eventKey(e) === id) || this.events()[0] || null;
  });

  totalPicks = computed(() => this.events().reduce((s, e) => s + (e.predictedFights || 0), 0));
  totalFights = computed(() => this.events().reduce((s, e) => s + (e.totalFights || 0), 0));

  constructor(private api: UfcApiService, public i18n: I18nService, private http: HttpClient, private photos: FighterPhotoService) {}

  ngOnInit(): void { this.load(true); this.loadScoreboard(); }

  loadScoreboard(): void {
    this.api.predictionStats().subscribe({
      next: (r: any) => this.scoreboard.set(r?.data || null),
      error: () => this.scoreboard.set(null),
    });
  }

  load(syncFirst = false): void {
    this.loading.set(true);
    this.error.set('');
    const applyList = (list: UpcomingEventDto[]) => {
      const sorted = (list || []).map(ev => ({
        ...ev,
        fights: [...(ev.fights || [])].sort((a: any, b: any) => (b.boutOrder ?? 0) - (a.boutOrder ?? 0) || (a.publicId || '').localeCompare(b.publicId || ''))
      }));
      this.events.set(sorted);
      this.seedDrafts(sorted);
      this.photos.resolveMissing(sorted.flatMap(ev => (ev.fights || []).flatMap(f => [
        { name: f.fighterAName, photoUrl: f.fighterAPhotoUrl },
        { name: f.fighterBName, photoUrl: f.fighterBPhotoUrl },
      ]))); 
      if (!this.selectedEventId() && sorted.length) this.selectedEventId.set(this.eventKey(sorted[0]));
      if (this.selectedEventId() && !sorted.find(e => this.eventKey(e) === this.selectedEventId()) && sorted.length) {
        this.selectedEventId.set(this.eventKey(sorted[0]));
      }
      this.loading.set(false);
    };
    const loadLocalFallback = (msg?: string) => {
      this.http.get<any>('/upcoming_fights.json').subscribe({
        next: (raw: any) => {
          const list = this.normalizeLocal(raw);
          if (list.length) { if (msg) this.info.set(msg); applyList(list); }
          else { this.error.set(this.i18n.lang() === 'en' ? 'No upcoming fights found.' : 'Nenhuma luta futura encontrada.'); this.loading.set(false); }
        },
        error: () => { this.error.set(this.i18n.lang() === 'en' ? 'Could not load upcoming fights. Start backend or sync data.' : 'Não foi possível carregar as próximas lutas. Inicie o backend ou sincronize os dados.'); this.loading.set(false); }
      });
    };
    const doLoad = () => this.api.upcomingPredictions(false).subscribe({
      next: (res: any) => {
        const list: UpcomingEventDto[] = ((res?.data || res || []) as UpcomingEventDto[]).filter(e => (e.fights || []).length > 0);
        if (list.length) { applyList(list); return; }
        loadLocalFallback(this.i18n.lang() === 'en' ? 'Showing local upcoming fights (backend has no future fights yet).' : 'Mostrando lutas futuras locais (backend ainda sem lutas futuras).');
      },
      error: () => loadLocalFallback(this.i18n.lang() === 'en' ? 'Backend unavailable: showing local upcoming fights.' : 'Backend indisponível: mostrando lutas futuras locais.')
    });
    if (syncFirst) {
      this.syncing.set(true);
      this.api.syncUpcomingFights(365).subscribe({
        next: (res: any) => { const d = res?.data || {}; this.info.set(this.i18n.lang() === 'en' ? `Sync done (${d.created||0} new, ${d.updated||0} updated).` : `Sincronização concluída (${d.created||0} novas, ${d.updated||0} atualizadas).`); this.syncing.set(false); doLoad(); },
        error: () => { this.syncing.set(false); this.info.set(this.i18n.lang() === 'en' ? 'Sync unavailable (showing saved/local data).' : 'Sincronização indisponível (mostrando dados salvos/locais).'); doLoad(); }
      });
    } else {
      doLoad();
    }
  }

  private normalizeLocal(raw: any): UpcomingEventDto[] {
    const events = (raw?.events || []) as any[];
    const today = new Date(); today.setHours(0,0,0,0);
    return events.map((ev: any, ei: number) => {
      const dateStr = (ev.eventDate || '').slice(0,10);
      const d = dateStr ? new Date(dateStr + 'T00:00:00') : null;
      const daysUntil = d ? Math.round((d.getTime() - today.getTime()) / 86400000) : 999;
      const fights: UpcomingFightDto[] = (ev.fights || []).map((f: any, fi: number) => ({
        publicId: f.publicId || `local-${ei}-${fi}-${(f.fighterAName||'a').replace(/\s+/g,'_')}-${(f.fighterBName||'b').replace(/\s+/g,'_')}`,
        eventPublicId: ev.eventPublicId || `local-event-${ei}`,
        eventName: ev.eventName || 'UFC Event',
        eventDate: dateStr || undefined,
        city: ev.city, country: ev.country, arenaName: ev.arenaName,
        fighterAName: f.fighterAName || 'TBD', fighterAPublicId: f.fighterAPublicId || null, fighterAPhotoUrl: f.fighterAPhotoUrl || null,
        fighterBName: f.fighterBName || 'TBD', fighterBPublicId: f.fighterBPublicId || null, fighterBPhotoUrl: f.fighterBPhotoUrl || null,
        division: f.division || '', scheduledRounds: f.scheduledRounds || 3, boutOrder: f.boutOrder ?? fi, titleFight: !!f.titleFight,
        sourceName: ev.sourceName || 'local',
        prediction: null,
      }));
      return {
        eventPublicId: ev.eventPublicId || `local-event-${ei}`,
        eventName: ev.eventName || 'UFC Event',
        eventDate: dateStr || undefined,
        city: ev.city, country: ev.country, arenaName: ev.arenaName,
        sourceName: ev.sourceName || 'local',
        daysUntil,
        lockedForPredictions: daysUntil <= 1,
        totalFights: fights.length,
        predictedFights: 0,
        fights,
      } as UpcomingEventDto;
    }).filter((e: UpcomingEventDto) => e.daysUntil >= -1 && (e.fights||[]).length > 0)
      .sort((a:UpcomingEventDto,b:UpcomingEventDto) => (a.eventDate||'').localeCompare(b.eventDate||''));
  }


  sync(): void { this.load(true); }

  seedDrafts(events: UpcomingEventDto[]): void {
    const map = { ...this.drafts() };
    for (const ev of events) {
      for (const f of (ev.fights || [])) {
        if (!map[f.publicId]) {
          const p = f.prediction;
          map[f.publicId] = {
            winnerId: p?.pickedWinnerPublicId || '',
            method: (p?.predictedMethod as PickMethod) || '',
            round: p?.predictedRound ?? null,
            confidence: (p?.confidence as any) || '',
            notes: p?.notes || ''
          };
        }
      }
    }
    this.drafts.set(map);
  }

  eventKey(ev: UpcomingEventDto): string { return ev.eventPublicId || `${ev.eventName}|${ev.eventDate || ''}`; }
  selectEvent(ev: UpcomingEventDto): void { this.selectedEventId.set(this.eventKey(ev)); }

  draft(f: UpcomingFightDto): Draft {
    return this.drafts()[f.publicId] || { winnerId: '', method: '', round: null, confidence: '', notes: '' };
  }
  setDraft(f: UpcomingFightDto, patch: Partial<Draft>): void {
    const cur = this.draft(f);
    const next: Draft = { ...cur, ...patch };
    if (next.method === 'DECISION') next.round = null;
    this.drafts.set({ ...this.drafts(), [f.publicId]: next });
  }

  pickWinner(f: UpcomingFightDto, side: 'A'|'B'): void {
    if (this.isLocked(f)) return;
    const id = side === 'A' ? (f.fighterAPublicId || f.fighterAName) : (f.fighterBPublicId || f.fighterBName);
    this.setDraft(f, { winnerId: id || '' });
  }
  isPicked(f: UpcomingFightDto, side: 'A'|'B'): boolean {
    const id = side === 'A' ? (f.fighterAPublicId || f.fighterAName) : (f.fighterBPublicId || f.fighterBName);
    return !!id && this.draft(f).winnerId === id;
  }

  isLocked(f: UpcomingFightDto): boolean {
    if (f.prediction?.locked) return true;
    const ev = this.selectedEvent();
    return !!ev?.lockedForPredictions;
  }

  canSave(f: UpcomingFightDto): boolean {
    const d = this.draft(f);
    if (!d.winnerId || !d.method) return false;
    if (d.method !== 'DECISION' && (!d.round || d.round < 1)) return false;
    return !this.isLocked(f);
  }

  saveFight(f: UpcomingFightDto): void {
    if (!this.canSave(f)) return;
    if (String(f.publicId || '').startsWith('local-')) {
      this.info.set(this.i18n.lang() === 'en' ? 'Start the backend to save predictions (local preview only).' : 'Inicie o backend para salvar palpites (modo prévia local).');
      return;
    }
    const d = this.draft(f);
    this.savingKey.set(f.publicId);
    this.api.saveFightPrediction(f.publicId, {
      pickedWinnerPublicId: d.winnerId,
      predictedMethod: d.method,
      predictedRound: d.method === 'DECISION' ? null : d.round,
      confidence: d.confidence || null,
      notes: d.notes || null
    }).subscribe({
      next: (res: any) => {
        const saved = res?.data || res;
        // update local event/fight prediction
        const evs = this.events().map(ev => ({
          ...ev,
          fights: (ev.fights || []).map(ff => ff.publicId === f.publicId ? { ...ff, prediction: saved?.prediction || ff.prediction } : ff)
        }));
        // recompute predicted counts
        for (const ev of evs) { ev.predictedFights = (ev.fights||[]).filter(x => x.prediction?.pickedWinnerPublicId || x.prediction?.pickedWinnerName).length; }
        this.events.set(evs);
        // sync draft from saved
        const p = saved?.prediction;
        if (p) this.setDraft(f, { winnerId: p.pickedWinnerPublicId || '', method: p.predictedMethod || '', round: p.predictedRound ?? null, confidence: (p.confidence as any) || '', notes: p.notes || '' });
        this.savingKey.set(null);
        this.info.set(this.i18n.lang() === 'en' ? 'Prediction saved.' : 'Palpite salvo.');
      },
      error: (err: any) => {
        this.savingKey.set(null);
        const msg = err?.error?.message || err?.error?.errors?.[0] || (this.i18n.lang() === 'en' ? 'Could not save prediction.' : 'Não foi possível salvar o palpite.');
        this.info.set(msg);
        // refresh to reflect lock state
        this.api.upcomingPredictions(false).subscribe({ next: (r:any) => { const list=r?.data||r||[]; const sorted=(list as UpcomingEventDto[]).map(ev => ({...ev, fights:[...(ev.fights||[])].sort((a:any,b:any)=>(b.boutOrder??0)-(a.boutOrder??0))})); this.events.set(sorted); this.seedDrafts(sorted);} });
      }
    });
  }

  photo(url?: string | null, name?: string | null): string { return this.photos.photo(url, name); }
  onImgError(ev: Event): void { this.photos.onImgError(ev); }


  methodLabel(m?: string | null): string {
    const en = this.i18n.lang() === 'en';
    switch (m) { case 'DECISION': return en ? 'Decision' : 'Decisão'; case 'KO_TKO': return 'KO/TKO'; case 'SUBMISSION': return en ? 'Submission' : 'Finalização'; default: return '-'; }
  }
  confidenceLabel(c?: string | null): string {
    const en = this.i18n.lang() === 'en';
    switch (c) { case 'HIGH': return en ? 'High' : 'Alta'; case 'MEDIUM': return en ? 'Medium' : 'Média'; case 'LOW': return en ? 'Low' : 'Baixa'; default: return en ? 'Confidence' : 'Confiança'; }
  }
  roundsFor(f: UpcomingFightDto): number[] { const max = f.scheduledRounds && f.scheduledRounds > 0 ? f.scheduledRounds : 5; return Array.from({length:max}, (_,i)=>i+1); }

  lockLabel(ev: UpcomingEventDto): string {
    const en = this.i18n.lang() === 'en';
    if (ev.lockedForPredictions) return en ? 'Locked (D-1 reached)' : 'Bloqueado (faltou 1 dia)';
    if (ev.daysUntil <= 1) return en ? 'Locks soon' : 'Bloqueia em breve';
    return en ? `${ev.daysUntil} days left` : `${ev.daysUntil} dias restantes`;
  }

  progressPct(ev: UpcomingEventDto): number {
    if (!ev.totalFights) return 0;
    return Math.round((ev.predictedFights / ev.totalFights) * 100);
  }
}

