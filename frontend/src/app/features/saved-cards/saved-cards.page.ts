import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { UfcApiService } from '../../core/services/ufc-api.service';
import { CardPosterPdfService } from '../../core/services/card-poster-pdf.service';
import { I18nService } from '../../core/services/i18n.service';
import { FighterPhotoService } from '../../core/services/fighter-photo.service';

@Component({
  selector: 'app-saved-cards-page',
  standalone: true,
  imports: [CommonModule],
  template: `
    <section class="saved-page">
      <header class="hero">
        <div>
          <p class="kicker"><span class="kicker-line"></span>Biblioteca do Usuário</p>
          <h2>Cards <span class="accent">Criados</span></h2>
          <p class="lead">Visualize todos os seus cards salvos, reabra para editar ou gere o Poster Oficial em PDF.</p>
        </div>
        <button type="button" class="btn-primary" (click)="router.navigate(['/card-creator'])">+ Criar Novo Card</button>
      </header>

      @if (loading()) { <div class="empty">Carregando cards salvos...</div> }

      <div class="cards-grid">
        @for (c of cards(); track c.publicId) {
          <article class="card-tile">
            <div class="tile-top">
              <span class="type">{{ c.type === 'NUMERADO' ? 'PPV Numerado' : 'Fight Night' }}</span>
            </div>
            <h3>{{ c.name }}</h3>
            <p class="meta">{{ c.eventDate || 'Data não definida' }} · {{ c.city || '-' }}, {{ c.country || '-' }}</p>
            <p class="arena">{{ c.arenaName || 'Sem arena vinculada' }} · <strong>{{ c.fights?.length || 0 }}</strong> lutas</p>

            @if (mainEventPair(c); as head) {
              <div class="main-headliner">
                <span class="hl-badge">MAIN EVENT</span>
                <div class="hl-match">
                  <img class="hl-photo" [src]="photo(head.aPhoto, head.aName)" [alt]="head.aName" loading="lazy" (error)="onImgError($event)" />
                  <span class="hl-name">{{ head.a }}</span>
                  <span class="hl-x">×</span>
                  <span class="hl-name">{{ head.b }}</span>
                  <img class="hl-photo" [src]="photo(head.bPhoto, head.bName)" [alt]="head.bName" loading="lazy" (error)="onImgError($event)" />
                </div>
              </div>
            }

            <div class="tile-actions">
              <button type="button" class="btn-primary" (click)="openInCreator(c.publicId)">Abrir no Criador</button>
              <button type="button" class="btn-ghost" (click)="generatePdf(c)">Gerar Poster PDF</button>
              <button type="button" class="btn-danger" (click)="remove(c.publicId)">Excluir</button>
            </div>
          </article>
        }
        @if (!loading() && !cards().length) {
          <div class="empty">Nenhum card salvo ainda. Crie o primeiro no Criador de Cards.</div>
        }
      </div>
    </section>
  `,
  styles: [`
    .saved-page { display: flex; flex-direction: column; gap: 1.2rem; color: var(--text); }
    .hero { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 1rem; padding: 1.3rem 1.5rem; border-radius: 14px; background: var(--hero-bg); border: 1px solid var(--line); }
    .kicker { display: flex; align-items: center; gap: .5rem; font-size: .76rem; text-transform: uppercase; letter-spacing: .1em; color: var(--red-soft); margin: 0 0 .3rem; }
    .kicker-line { width: 22px; height: 2px; background: var(--red); }
    h2 { font-family: 'Barlow Condensed', sans-serif; font-size: 2rem; margin: 0; }
    .accent { color: var(--red-soft); }
    .lead { margin: .35rem 0 0; color: var(--text-muted); font-size: .92rem; }
    .cards-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(310px, 1fr)); gap: 1rem; }
    .card-tile { background: var(--surface); border: 1px solid var(--line); border-radius: 13px; padding: 1.1rem; display: flex; flex-direction: column; gap: .55rem; box-shadow: var(--shadow); }
    .tile-top { display: flex; justify-content: space-between; font-size: .76rem; }
    .ver { background: rgba(212, 177, 90, .18); color: var(--gold); padding: .15rem .5rem; border-radius: 6px; font-weight: 700; }
    .type { color: var(--text-muted); text-transform: uppercase; letter-spacing: .05em; }
    h3 { margin: 0; font-family: 'Barlow Condensed', sans-serif; font-size: 1.4rem; }
    .meta, .arena { margin: 0; font-size: .82rem; color: var(--text-soft); }
    .main-headliner { margin: .35rem 0 .1rem; padding: .6rem .8rem; border-radius: 9px; border: 1px solid rgba(225, 6, 0, .26); border-left: 3px solid var(--red); background: linear-gradient(90deg, rgba(225, 6, 0, .12) 0%, rgba(255, 255, 255, .02) 100%); display: flex; align-items: center; justify-content: space-between; gap: .75rem; flex-wrap: wrap; }
    .hl-badge { font-size: .65rem; font-weight: 800; letter-spacing: .12em; text-transform: uppercase; color: var(--gold); background: rgba(212, 177, 90, .14); border: 1px solid rgba(212, 177, 90, .35); padding: .18rem .48rem; border-radius: 999px; }
    .hl-match { display: inline-flex; align-items: center; gap: .42rem; font-family: 'Barlow Condensed', sans-serif; font-size: 1.32rem; font-weight: 900; font-style: italic; letter-spacing: .04em; text-transform: uppercase; color: var(--text); }
    .hl-x { color: var(--red-soft); font-size: 1.05rem; font-weight: 800; }
    .hl-photo { width: 36px; height: 36px; object-fit: cover; object-position: top center; border-radius: 50%; background: var(--chip-bg-2); border: 1px solid var(--line); }
    .tile-actions { display: flex; gap: .45rem; flex-wrap: wrap; margin-top: auto; padding-top: .6rem; }
    .btn-primary { background: var(--red); color: #fff; border: 0; border-radius: 8px; padding: .5rem .9rem; font-weight: 700; cursor: pointer; font-size: .82rem; }
    .btn-ghost { background: var(--chip-bg-2); color: var(--text); border: 1px solid var(--line-strong); border-radius: 8px; padding: .5rem .85rem; cursor: pointer; font-size: .82rem; }
    .btn-danger { background: rgba(239, 68, 68, .14); color: #fca5a5; border: 1px solid rgba(239, 68, 68, .3); border-radius: 8px; padding: .5rem .8rem; cursor: pointer; font-size: .82rem; }
    .empty { padding: 2rem; text-align: center; background: var(--surface); border: 1px dashed var(--line-strong); border-radius: 12px; color: var(--text-muted); }
  `]
})
export class SavedCardsPage implements OnInit {
  cards = signal<any[]>([]);
  loading = signal(true);

  constructor(
    private api: UfcApiService,
    private posterPdf: CardPosterPdfService,
    public router: Router,
    public i18n: I18nService,
    private photos: FighterPhotoService,
  ) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.eventCards({ size: 50, sort: 'updatedAt', dir: 'desc' }).subscribe({
      next: (r: any) => {
        const list = r?.data || [];
        this.cards.set(list);
        this.photos.resolveMissing(list.flatMap((c: any) => (c.fights || []).flatMap((f: any) => [f.fighterA, f.fighterB])));
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  openInCreator(publicId: string): void {
    this.router.navigate(['/card-creator'], { queryParams: { cardId: publicId } });
  }

  generatePdf(card: any): void {
    this.posterPdf.openPosterPdf(card, this.i18n.lang());
  }

  remove(publicId: string): void {
    this.api.deleteEventCard(publicId).subscribe({ next: () => this.load() });
  }

  mainEventPair(card: any): { a: string; b: string; aName: string; bName: string; aPhoto?: string; bPhoto?: string } | null {
    const fights: any[] = card?.fights || [];
    if (!fights.length) return null;
    const main = fights.find((f) => f.boutType === 'MAIN_EVENT') || fights[0];
    return {
      a: this.lastName(main?.fighterA?.name),
      b: this.lastName(main?.fighterB?.name),
      aName: main?.fighterA?.name || 'TBD',
      bName: main?.fighterB?.name || 'TBD',
      aPhoto: main?.fighterA?.photoUrl,
      bPhoto: main?.fighterB?.photoUrl,
    };
  }

  photo(url?: string | null, name?: string | null): string {
    return this.photos.photo(url, name);
  }

  onImgError(ev: Event): void {
    this.photos.onImgError(ev);
  }

  private lastName(full?: string): string {
    if (!full) return 'TBD';
    const parts = full.trim().split(/\s+/);
    return parts.length > 1 ? parts[parts.length - 1] : parts[0];
  }
}
