import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
  {
    path: 'dashboard',
    title: 'UFC Analytics | Início',
    loadComponent: () =>
      import('./features/dashboard/dashboard.page').then((m) => m.DashboardPage)
  },
  {
    path: 'card-creator',
    title: 'UFC Analytics | Criador de Cards',
    loadComponent: () =>
      import('./features/card-creator/card-creator.page').then((m) => m.CardCreatorPage)
  },
  {
    path: 'saved-cards',
    title: 'UFC Analytics | Cards Salvos',
    loadComponent: () =>
      import('./features/saved-cards/saved-cards.page').then((m) => m.SavedCardsPage)
  },
  {
    path: 'rankings',
    title: 'UFC Analytics | Rankings',
    loadComponent: () =>
      import('./features/rankings/rankings.page').then((m) => m.RankingsPage)
  },
  {
    path: 'past-events',
    title: 'UFC Analytics | Eventos Anteriores',
    loadComponent: () =>
      import('./features/past-events/past-events.page').then((m) => m.PastEventsPage)
  },
  {
    path: 'api-status',
    title: 'UFC Analytics | Status da API',
    loadComponent: () =>
      import('./features/api-status/api-status.page').then((m) => m.ApiStatusPage)
  },
  { path: '**', redirectTo: 'dashboard' }
];

