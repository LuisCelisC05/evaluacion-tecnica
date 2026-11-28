import { ChangeDetectionStrategy, Component, OnDestroy, effect, inject, signal, untracked } from '@angular/core';
import { Subscription } from 'rxjs';
import { ApiError } from '../../../../core/interceptors/http-error.interceptor';
import { SessionService } from '../../../../core/services/session.service';
import { CadenaCustodia } from '../../components/cadena-custodia/cadena-custodia';
import { EventoForm } from '../../components/evento-form/evento-form';
import { SessionBar } from '../../components/session-bar/session-bar';
import { PrecintoSearch } from '../../components/precinto-search/precinto-search';
import { Precinto } from '../../models/precinto.model';
import { PrecintoService } from '../../services/precinto.service';

type EstadoBusqueda = 'inicial' | 'cargando' | 'ok' | 'noEncontrado' | 'error';

/** Contenedor de la pantalla de garita: búsqueda, estado y cadena de custodia. */
@Component({
  selector: 'app-garita-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [PrecintoSearch, CadenaCustodia, EventoForm, SessionBar],
  template: `
    <header class="border-b border-slate-300 bg-slate-50 p-4">
      <div class="mx-auto max-w-6xl">
        <app-session-bar />
      </div>
    </header>
    <main id="contenido" tabindex="-1" class="mx-auto max-w-6xl p-4 sm:p-6">
      <h1 class="text-2xl font-semibold text-slate-900">Garita: custodia de precintos</h1>

      @if (!session.activa()) {
        <p class="mt-4">Inicie sesión para consultar precintos.</p>
      } @else {
        <section aria-labelledby="buscar-titulo" class="mt-6">
          <h2 id="buscar-titulo" class="mb-2 text-xl font-semibold text-slate-900">Buscar precinto</h2>
          <app-precinto-search [cargando]="estado() === 'cargando'" (buscar)="buscar($event)" />
        </section>

        <div role="status" aria-live="polite" class="mt-4 min-h-6">
          @if (estado() === 'cargando') {
            <p>Buscando el precinto…</p>
          } @else if (mensaje() !== '') {
            <p [class]="estado() === 'ok' ? 'text-slate-900' : 'font-medium text-red-700'">
              {{ mensaje() }}
            </p>
          }
        </div>

        @if (precinto(); as p) {
          <section aria-labelledby="cadena-titulo" class="mt-4">
            <h2 id="cadena-titulo" class="mb-2 text-xl font-semibold text-slate-900">
              Cadena de custodia
            </h2>
            <app-cadena-custodia [precinto]="p" />
          </section>

          @if (session.rol() === 'INSPECTOR') {
            <section aria-labelledby="registro-titulo" class="mt-8">
              <h2 id="registro-titulo" class="mb-2 text-xl font-semibold text-slate-900">
                Registrar evento
              </h2>
              <app-evento-form [serial]="p.serial" (registrado)="actualizar(p.serial)" />
            </section>
          }
        }
      }
    </main>
  `,
})
export class GaritaPage implements OnDestroy {
  protected readonly session = inject(SessionService);
  private readonly service = inject(PrecintoService);

  protected readonly estado = signal<EstadoBusqueda>('inicial');
  protected readonly mensaje = signal('');
  protected readonly precinto = signal<Precinto | null>(null);
  private suscripcion?: Subscription;

  constructor() {
    // Al cerrar sesión se descarta la cadena (incluye cédulas) y se cancela la consulta en curso.
    effect(() => {
      this.session.cierres();
      untracked(() => this.limpiar());
    });
  }

  buscar(serial: string): void {
    this.suscripcion?.unsubscribe();
    this.estado.set('cargando');
    this.mensaje.set('');
    this.precinto.set(null);
    this.suscripcion = this.service.buscar(serial).subscribe({
      next: (p) => {
        this.precinto.set(p);
        this.estado.set('ok');
        this.mensaje.set(`Precinto ${p.serial} encontrado. Estado: ${p.estado}.`);
      },
      error: (e: ApiError) => this.fallo(e),
    });
  }

  /** Recarga la cadena sin ocultarla ni destruir el formulario (conserva el mensaje de resultado). */
  actualizar(serial: string): void {
    this.suscripcion?.unsubscribe();
    this.suscripcion = this.service.buscar(serial).subscribe({
      next: (p) => this.precinto.set(p),
      error: () => this.mensaje.set('El evento se registró, pero no fue posible actualizar la cadena. Busque de nuevo.'),
    });
  }

  private fallo(e: ApiError): void {
    this.precinto.set(null);
    if (e.status === 404) {
      this.estado.set('noEncontrado');
      this.mensaje.set('No existe un precinto con ese serial.');
    } else {
      this.estado.set('error');
      this.mensaje.set(
        e.status === 422 || e.status === 401 || e.status === 403
          ? e.errors.join(' ')
          : 'No fue posible consultar el precinto. Intente de nuevo.',
      );
    }
  }

  private limpiar(): void {
    this.suscripcion?.unsubscribe();
    this.estado.set('inicial');
    this.mensaje.set('');
    this.precinto.set(null);
  }

  ngOnDestroy(): void {
    this.suscripcion?.unsubscribe();
  }
}
