import { ChangeDetectionStrategy, Component } from '@angular/core';

/** Pagina placeholder. Reemplazar o eliminar al crear la primera funcionalidad real. */
@Component({
  selector: 'app-home-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="mx-auto max-w-3xl p-6">
      <h1 class="text-2xl font-semibold text-slate-800">Evalu</h1>
      <p class="mt-2 text-slate-600">Esqueleto listo. Implementar funcionalidades en modules/.</p>
    </main>
  `,
})
export class HomePage {}
