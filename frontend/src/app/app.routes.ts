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
    path: 'next-fights',
    title: 'UFC Analytics | Próximas Lutas',
    loadComponent: () =>
      import('./features/next-fights/next-fights.page').then((m) => m.NextFightsPage)
  },
  {
    path: 'predictions',
    title: 'UFC Analytics | Palpites',
    loadComponent: () =>
      import('./features/predictions/predictions.page').then((m) => m.PredictionsPage)
  },
  {
    path: 'api-status',
    title: 'UFC Analytics | Status da API',
    loadComponent: () =>
      import('./features/api-status/api-status.page').then((m) => m.ApiStatusPage)
  },
  {
    path: 'favorites',
    title: 'UFC Analytics | Meus Lutadores',
    loadComponent: () =>
      import('./features/favorites/favorites.page').then((m) => m.FavoritesPage)
  },
  {
    path: 'fighters/:publicId',
    title: 'UFC Analytics | Lutador',
    loadComponent: () =>
      import('./features/fighter/fighter.page').then((m) => m.FighterPage)
  },
  {
    path: 'wishlist',
    title: 'UFC Analytics | Lutas Mais Aguardadas',
    loadComponent: () =>
      import('./features/wishlist/wishlist.page').then((m) => m.WishlistPage)
  },
  {
    path: 'belts',
    title: 'UFC Analytics | Cinturões',
    loadComponent: () =>
      import('./features/belts/belts.page').then((m) => m.BeltsPage)
  },
  {
    path: 'alerts',
    title: 'UFC Analytics | Alertas',
    loadComponent: () =>
      import('./features/alerts/alerts.page').then((m) => m.AlertsPage)
  },
  {
    path: 'live',
    title: 'UFC Analytics | Noite de Luta',
    loadComponent: () =>
      import('./features/live/live.page').then((m) => m.LivePage)
  },
  { path: '**', redirectTo: 'dashboard' }
];

