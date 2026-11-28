import { Routes } from '@angular/router';

export const GARITA_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () => import('./pages/garita-page/garita-page').then((m) => m.GaritaPage),
  },
];
