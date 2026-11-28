import { Routes } from '@angular/router';

/** Cada funcionalidad se registra con loadChildren (lazy loading). */
export const routes: Routes = [
  {
    path: 'garita',
    loadChildren: () => import('./modules/garita/garita.routes').then((m) => m.GARITA_ROUTES),
  },
  { path: '', pathMatch: 'full', redirectTo: 'garita' },
  { path: '**', redirectTo: 'garita' },
];
