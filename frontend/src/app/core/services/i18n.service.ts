import { Injectable, signal } from '@angular/core';

export type AppLang = 'pt' | 'en';

const DICT: Record<AppLang, Record<string, string>> = {
  pt: {
    'nav.panel': 'Painel',
    'nav.dashboard': 'Início',
    'nav.cardCreator': 'Criador de Cards',
    'nav.savedCards': 'Cards Salvos',
    'nav.rankings': 'Rankings',
    'nav.apiStatus': 'Status da API',
    'nav.pastEvents': 'Eventos Anteriores',
    'nav.nextFights': 'Próximas Lutas',
    'nav.predictions': 'Palpites',
    'nav.active': 'Ativo',
    'nav.brandTag': 'Inteligência em combate',
    'nav.version': 'Versão 1.0',
    'nav.platformSub': 'Plataforma UFC Analytics',
    'cc.titlePre': 'Criador & Analisador de',
    'cc.titleAccent': 'Cards',
    'cc.viewAll': 'Ver tudo (vertical)',
    'cc.viewFocused': 'Modo focado (1 por vez)',
    'cc.genPdf': 'Gerar Poster PDF',
    'cc.newCard': 'Novo Card',
    'cc.saveNew': 'Salvar Alterações',
    'cc.save': 'Salvar Card',
    'cc.saving': 'Salvando...',
    'cc.step1': 'Evento & Arena',
    'cc.step2': 'Montar Card',
    'cc.step3': 'Valências & Comparador',
    'cc.step4': 'Análises & Matchmaking',
    'cc.step5': 'Simulador 1.000x',
    'cc.step6': 'Salvos & Versões',
    'cc.addFight': '+ Adicionar ao Card',
    'cc.analyzeCard': 'Calcular Nota do Card',
    'cc.simFight': 'Simular Luta Atual',
    'cc.simCard': 'Simular Card Completo',
    'cc.mediaRank': 'Média',
    'cc.metaRank': 'Meta (P4P)',
  },
  en: {
    'nav.panel': 'Dashboard',
    'nav.dashboard': 'Home',
    'nav.cardCreator': 'Card Builder',
    'nav.savedCards': 'Saved Cards',
    'nav.rankings': 'Rankings',
    'nav.apiStatus': 'API Status',
    'nav.pastEvents': 'Past Events',
    'nav.nextFights': 'Next Fights',
    'nav.predictions': 'Predictions',
    'nav.active': 'Live',
    'nav.brandTag': 'Combat intelligence',
    'nav.version': 'Version 1.0',
    'nav.platformSub': 'UFC Analytics Platform',
    'cc.titlePre': 'Event Card',
    'cc.titleAccent': 'Builder & Analyzer',
    'cc.viewAll': 'View all (vertical)',
    'cc.viewFocused': 'Focused mode (1 at a time)',
    'cc.genPdf': 'Generate Poster PDF',
    'cc.newCard': 'New Card',
    'cc.saveNew': 'Save Changes',
    'cc.save': 'Save Card',
    'cc.saving': 'Saving...',
    'cc.step1': 'Event & Arena',
    'cc.step2': 'Build Card',
    'cc.step3': 'Valences & Comparator',
    'cc.step4': 'Analysis & Matchmaking',
    'cc.step5': 'Simulator 1,000x',
    'cc.step6': 'Saved & Versions',
    'cc.addFight': '+ Add to Card',
    'cc.analyzeCard': 'Rate Full Card',
    'cc.simFight': 'Simulate Matchup',
    'cc.simCard': 'Simulate Full Card',
    'cc.mediaRank': 'Media',
    'cc.metaRank': 'Meta (P4P)',
  },
};

@Injectable({ providedIn: 'root' })
export class I18nService {
  readonly lang = signal<AppLang>(this.initialLang());

  private initialLang(): AppLang {
    const saved = localStorage.getItem('ua-lang');
    return saved === 'en' ? 'en' : 'pt';
  }

  toggle(): void {
    this.setLang(this.lang() === 'pt' ? 'en' : 'pt');
  }

  setLang(next: AppLang): void {
    this.lang.set(next);
    localStorage.setItem('ua-lang', next);
  }

  t(key: string): string {
    const l = this.lang();
    return DICT[l][key] ?? DICT.pt[key] ?? key;
  }

  navName(id: string, fallback: string): string {
    const map: Record<string, string> = {
      dashboard: 'nav.dashboard',
      'card-creator': 'nav.cardCreator',
      'saved-cards': 'nav.savedCards',
      rankings: 'nav.rankings',
      'past-events': 'nav.pastEvents',
      'next-fights': 'nav.nextFights',
      'predictions': 'nav.predictions',
      'api-status': 'nav.apiStatus',
    };
    return map[id] ? this.t(map[id]) : fallback;
  }
}

