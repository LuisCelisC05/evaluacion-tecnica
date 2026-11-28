import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Rol, SessionService } from '../../../../core/services/session.service';

interface UsuarioSimulado {
  usuario: string;
  rol: Rol;
}

/** Usuarios de prueba: en producción los entregaría el gateway corporativo. */
export const USUARIOS_SIMULADOS: UsuarioSimulado[] = [
  { usuario: 'INS-114', rol: 'INSPECTOR' },
  { usuario: 'INS-207', rol: 'INSPECTOR' },
  { usuario: 'SUP-001', rol: 'SUPERVISOR' },
];

@Component({
  selector: 'app-session-bar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  template: `
    <div class="flex flex-wrap items-center gap-3">
      @if (session.activa()) {
        <p>
          Sesión simulada: <strong>{{ session.usuario() }}</strong> con rol
          <strong>{{ session.rol() }}</strong>
        </p>
        <button
          type="button"
          (click)="session.cerrar()"
          class="min-h-10 min-w-10 rounded border border-slate-600 px-4 py-2 font-medium text-slate-900 hover:bg-slate-100"
        >
          Cerrar sesión
        </button>
      } @else {
        <label for="usuario-simulado" class="font-medium text-slate-900">Usuario simulado</label>
        <select
          id="usuario-simulado"
          [ngModel]="seleccion()"
          (ngModelChange)="seleccion.set($event)"
          class="min-h-10 rounded border border-slate-500 px-3 py-2"
        >
          @for (u of usuarios; track u.usuario) {
            <option [value]="u.usuario">{{ u.usuario }} ({{ u.rol }})</option>
          }
        </select>
        <button
          type="button"
          (click)="iniciar()"
          class="min-h-10 min-w-10 rounded bg-blue-800 px-4 py-2 font-medium text-white hover:bg-blue-900"
        >
          Iniciar sesión
        </button>
      }
    </div>
  `,
})
export class SessionBar {
  protected readonly session = inject(SessionService);
  protected readonly usuarios = USUARIOS_SIMULADOS;
  protected readonly seleccion = signal(USUARIOS_SIMULADOS[0].usuario);

  iniciar(): void {
    const elegido = this.usuarios.find((u) => u.usuario === this.seleccion());
    if (elegido) {
      this.session.iniciar(elegido.usuario, elegido.rol);
    }
  }
}
