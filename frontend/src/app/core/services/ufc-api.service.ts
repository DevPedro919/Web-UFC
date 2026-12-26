import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';

export interface ApiListResponse<T> {
  data: T[];
  meta?: { page: number; size: number; totalElements: number; totalPages: number };
}
export interface ApiItemResponse<T> {
  data: T;
}
export interface Athlete {
  publicId: string;
  name: string;
  nickname?: string;
  nationality?: string;
  birthDate?: string;
  division?: string;
  stance?: string;
  fightingStyle?: string;
  team?: string;
  birthplace?: string;
  status?: string;
  age?: number;
  heightCm?: number;
  weightKg?: number;
  reachCm?: number;
  champion?: boolean;
  formerChampion?: boolean;
  rankingPosition?: number;
  photoUrl?: string;
  photoLicense?: string;
  record?: { wins?: number; losses?: number; draws?: number; noContests?: number };
  provenance?: { sourceName?: string; sourceUrl?: string; collectedAt?: string; validatedAt?: string };
  updatedAt?: string;
}
export interface Completeness {
  entityType: string;
  publicId: string;
  totalFields: number;
  presentFields: number;
  completenessPct: number;
  fields: Record<string, boolean>;
}

@Injectable({ providedIn: 'root' })
export class UfcApiService {
  private readonly base = 'http://localhost:8080/api/v1';
  constructor(private http: HttpClient) {}

  private params(opts: Record<string, any> = {}): HttpParams {
    let p = new HttpParams();
    Object.keys(opts || {}).forEach((k) => {
      if (opts[k] !== undefined && opts[k] !== null && opts[k] !== '') {
        p = p.set(k, String(opts[k]));
      }
    });
    return p;
  }

  // Athletes & Divisions
  athletes(opts: Record<string, any> = {}) {
    const merged = { size: 100, ...opts };
    return this.http.get<any>(`${this.base}/athletes`, { params: this.params(merged) });
  }
  listAthletes(q = '', size = 100) {
    return this.athletes({ q, size });
  }
  nationalities() {
    return this.http.get<any>(`${this.base}/athletes/nationalities`);
  }
  athlete(publicId: string) {
    return this.http.get<any>(`${this.base}/athletes/${publicId}`);
  }
  athleteProfile(publicId: string) {
    return this.http.get<any>(`${this.base}/athletes/${publicId}/profile`);
  }
  completeness(publicId: string) {
    return this.http.get<any>(`${this.base}/athletes/${publicId}/completeness`);
  }
  fights(publicId: string, opts: Record<string, any> = {}) {
    return this.http.get<any>(`${this.base}/athletes/${publicId}/fights`, { params: this.params(opts) });
  }
  stats(publicId: string) {
    return this.http.get<any>(`${this.base}/athletes/${publicId}/stats`);
  }
  athleteStats(publicId: string) {
    return this.stats(publicId);
  }
  valences(publicId: string) {
    return this.http.get<any>(`${this.base}/athletes/${publicId}/valences`);
  }
  evolution(publicId: string) {
    return this.http.get<any>(`${this.base}/athletes/${publicId}/evolution`);
  }
  compareAthletes(a: string, b: string) {
    return this.http.get<any>(`${this.base}/comparisons/athletes`, { params: this.params({ a, b }) });
  }
  divisions() {
    return this.http.get<any>(`${this.base}/divisions`);
  }
  rankings(opts: Record<string, any> = {}) {
    return this.http.get<any>(`${this.base}/rankings`, { params: this.params(opts) });
  }
  syncRankings() {
    return this.http.post<any>(`${this.base}/rankings/sync`, {});
  }

  // Arenas & Events
  arenas(opts: Record<string, any> = {}) {
    return this.http.get<any>(`${this.base}/arenas`, { params: this.params({ size: 100, ...opts }) });
  }
  arenaHistory(publicId: string) {
    return this.http.get<any>(`${this.base}/arenas/${publicId}/history`);
  }
  createArena(body: any) {
    return this.http.post<any>(`${this.base}/arenas`, body);
  }

  // Predictions / Upcoming fights
  beltTimeline(division?: string) { return this.http.get<any>(`${this.base}/belts/timeline`, { params: this.params({ division }) }); }
  wishlist() { return this.http.get<any>(`${this.base}/wishlist`); }
  alerts() { return this.http.get<any>(`${this.base}/alerts`); }
  addWishlist(body: any) { return this.http.post<any>(`${this.base}/wishlist`, body); }
  updateWishlist(publicId: string, body: any) { return this.http.put<any>(`${this.base}/wishlist/${publicId}`, body); }
  deleteWishlist(publicId: string) { return this.http.delete<any>(`${this.base}/wishlist/${publicId}`); }
  predictionStats() {
    return this.http.get<any>(`${this.base}/predictions/stats`);
  }
  upcomingPredictions(includePastDays = false) {
    return this.http.get<any>(`${this.base}/predictions/upcoming`, { params: this.params({ includePastDays }) });
  }
  saveFightPrediction(upcomingFightPublicId: string, body: any) {
    return this.http.put<any>(`${this.base}/predictions/upcoming/${upcomingFightPublicId}`, body);
  }
  syncUpcomingFights(daysAhead = 120) {
    return this.http.post<any>(`${this.base}/predictions/sync-upcoming?daysAhead=${daysAhead}`, {});
  }

  recentEvents(limit = 10) {
    return this.http.get<any>(`${this.base}/events/recent`, { params: this.params({ limit }) });
  }
  events(opts: Record<string, any> = {}) {
    return this.http.get<any>(`${this.base}/events`, { params: this.params({ size: 20, ...opts }) });
  }

  // Event Cards & Versions
  eventCards(opts: Record<string, any> = {}) {
    return this.http.get<any>(`${this.base}/event-cards`, { params: this.params({ size: 50, ...opts }) });
  }
  eventCard(publicId: string) {
    return this.http.get<any>(`${this.base}/event-cards/${publicId}`);
  }
  createEventCard(body: any) {
    return this.http.post<any>(`${this.base}/event-cards`, body);
  }
  updateEventCard(publicId: string, body: any) {
    return this.http.put<any>(`${this.base}/event-cards/${publicId}`, body);
  }
  deleteEventCard(publicId: string) {
    return this.http.delete<any>(`${this.base}/event-cards/${publicId}`);
  }
  cardVersions(publicId: string) {
    return this.http.get<any>(`${this.base}/event-cards/${publicId}/versions`);
  }
  cardVersion(publicId: string, version: number) {
    return this.http.get<any>(`${this.base}/event-cards/${publicId}/versions/${version}`);
  }
  compareCardVersions(publicId: string, from: number, to: number) {
    return this.http.get<any>(`${this.base}/event-cards/${publicId}/versions/compare`, {
      params: this.params({ from, to }),
    });
  }

  // Analysis & Matchmaking
  analysisWeights() {
    return this.http.get<any>(`${this.base}/analysis/weights`);
  }
  analyzeFight(body: any) {
    return this.http.post<any>(`${this.base}/analysis/fight`, body);
  }
  evaluateMatchmaking(body: any) {
    return this.http.post<any>(`${this.base}/analysis/matchmaking`, body);
  }
  matchmakingSuggestions(athletePublicId: string, limit = 10) {
    return this.http.get<any>(`${this.base}/analysis/matchmaking/suggestions`, {
      params: this.params({ athletePublicId, limit }),
    });
  }
  evaluateLocation(body: any) {
    return this.http.post<any>(`${this.base}/analysis/location`, body);
  }
  analyzeCard(cardPublicId: string) {
    return this.http.post<any>(`${this.base}/analysis/event-cards/${cardPublicId}`, {});
  }
  cardSuggestions(cardPublicId: string, limit = 5) {
    return this.http.get<any>(`${this.base}/analysis/event-cards/${cardPublicId}/suggestions`, {
      params: this.params({ limit }),
    });
  }

  // Simulations
  simulateFight(body: any) {
    return this.http.post<any>(`${this.base}/simulations/fight`, body);
  }
  startCardSimulation(cardPublicId: string, iterations = 1000, seed?: number) {
    return this.http.post<any>(
      `${this.base}/simulations/event-cards/${cardPublicId}`,
      {},
      { params: this.params({ iterations, seed }) },
    );
  }
  simulationJob(jobId: string) {
    return this.http.get<any>(`${this.base}/simulations/jobs/${jobId}`);
  }

  // Quality, Ingestion & Health
  quality() {
    return this.http.get<any>(`${this.base}/ingestion/quality/athletes`);
  }
  consistency() {
    return this.http.get<any>(`${this.base}/quality/consistency`);
  }
  conflicts(status = 'OPEN') {
    return this.http.get<any>(`${this.base}/quality/conflicts?status=${status}`);
  }
  runs() {
    return this.http.get<any>(`${this.base}/ingestion/runs`);
  }
  checkUpdates() {
    return this.http.get<any>(`${this.base}/ingestion/check-updates`);
  }
  dedupeFights(dryRun = false) {
    return this.http.post<any>(`${this.base}/ingestion/fights/dedupe?dryRun=${dryRun}`, {});
  }
  refreshRosterStatus(dryRun = false) {
    return this.http.post<any>(`${this.base}/ingestion/roster-status?dryRun=${dryRun}`, {});
  }

  backfillEspnPhotos(limit = 200) {
    return this.http.post<any>(`${this.base}/ingestion/photos/espn-backfill?limit=${limit}`, {});
  }
  syncLive(maxEvents = 10) {
    return this.http.post<any>(`${this.base}/ingestion/sync-live?maxEvents=${maxEvents}`, {});
  }
  health() {
    return this.http.get<any>(`http://localhost:8080/api/health`);
  }
}
