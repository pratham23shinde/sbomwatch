import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'SBOMwatch · Dependency exposure tracker',
    loadComponent: () => import('./features/landing/landing').then((m) => m.Landing),
  },
  {
    path: '',
    loadComponent: () => import('./features/shell/shell').then((m) => m.Shell),
    children: [
      {
        path: 'overview',
        title: 'Overview · SBOMwatch',
        loadComponent: () => import('./features/overview/overview').then((m) => m.Overview),
      },
      {
        path: 'services',
        title: 'Services · SBOMwatch',
        loadComponent: () => import('./features/services/services').then((m) => m.Services),
      },
      {
        path: 'services/:id',
        title: 'Service · SBOMwatch',
        loadComponent: () => import('./features/service-detail/service-detail').then((m) => m.ServiceDetail),
      },
      {
        path: 'advisories',
        title: 'Advisories · SBOMwatch',
        loadComponent: () => import('./features/advisories/advisories').then((m) => m.Advisories),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
