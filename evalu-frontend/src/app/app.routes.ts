import { Routes } from '@angular/router';

/** Cada funcionalidad se registra con loadChildren (lazy loading). */
export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    loadChildren: () => import('./modules/home/home.routes').then((m) => m.HOME_ROUTES),
  },
  { path: '**', redirectTo: '' },
];
