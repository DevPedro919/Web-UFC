import { Injectable } from '@angular/core';
import { ModuleNavItem } from '../models/module-nav-item.model';

@Injectable({ providedIn: 'root' })
export class ModuleRegistryService {
  private readonly modules: ModuleNavItem[] = [
    { id: 'dashboard', name: 'Início', path: '/dashboard', icon: 'home', description: 'Visão geral da plataforma UFC Analytics.', enabled: true },
    { id: 'card-creator', name: 'Criador de Cards', path: '/card-creator', icon: 'cards', description: 'Monte cards de eventos selecionando lutadores.', enabled: true },
    { id: 'saved-cards', name: 'Cards Salvos', path: '/saved-cards', icon: 'cards', description: 'Visualize seus cards salvos e gere o Poster Oficial em PDF.', enabled: true },
    { id: 'rankings', name: 'Rankings', path: '/rankings', icon: 'trophy', description: 'Rankings atuais da Meta (P4P) e Média (Categorias).', enabled: true },
    { id: 'past-events', name: 'Eventos Anteriores', path: '/past-events', icon: 'history', description: 'Últimos 10 eventos concluídos com vencedor, método e tempo.', enabled: true },
    { id: 'next-fights', name: 'Próximas Lutas', path: '/next-fights', icon: 'next', description: 'Planeje as próximas lutas após um card: para todos os lutadores ou só os selecionados.', enabled: true },
    { id: 'predictions', name: 'Palpites', path: '/predictions', icon: 'target', description: 'Palpites para cards futuros: vencedor, método e round. Bloqueia 1 dia antes do evento.', enabled: true },
    { id: 'favorites', name: 'Meus Lutadores', path: '/favorites', icon: 'star', description: 'Lutadores favoritos: próxima luta, ranking e alertas.', enabled: true },
    { id: 'wishlist', name: 'Lutas Aguardadas', path: '/wishlist', icon: 'flame', description: 'Wishlist 2027: lutas dos sonhos com hype, status e detecção de anúncio.', enabled: true },
    { id: 'belts', name: 'Cinturões', path: '/belts', icon: 'trophy', description: 'Linha do tempo dos cinturões: reinados, defesas e trocas de campeão por categoria.', enabled: true },
    { id: 'alerts', name: 'Alertas', path: '/alerts', icon: 'star', description: 'Favoritos com luta marcada, lutas aguardadas anunciadas e campeões.', enabled: true },
    { id: 'live', name: 'Noite de Luta', path: '/live', icon: 'target', description: 'Modo ao vivo: card do dia, contagem regressiva e seus palpites.', enabled: true },
    { id: 'api-status', name: 'Status da API', path: '/api-status', icon: 'api', description: 'Saúde da API v1 e dados reais por lutador.', enabled: true }
  ];
  getModules(): ModuleNavItem[] { return this.modules.filter((m) => m.enabled); }
}