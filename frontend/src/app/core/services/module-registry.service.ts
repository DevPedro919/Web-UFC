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
    { id: 'api-status', name: 'Status da API', path: '/api-status', icon: 'api', description: 'Saúde da API v1 e dados reais por lutador.', enabled: true }
  ];
  getModules(): ModuleNavItem[] { return this.modules.filter((m) => m.enabled); }
}