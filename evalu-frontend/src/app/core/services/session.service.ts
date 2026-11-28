import { Injectable, computed, signal } from '@angular/core';

export type Rol = 'INSPECTOR' | 'SUPERVISOR';

/**
 * Sesión simulada: el gateway real entregaría X-Usuario y X-Rol. Solo vive en memoria; nunca se
 * guarda en localStorage ni sessionStorage.
 */
@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly _usuario = signal<string | null>(null);
  private readonly _rol = signal<Rol | null>(null);
  private readonly _cierres = signal(0);

  readonly usuario = this._usuario.asReadonly();
  readonly rol = this._rol.asReadonly();
  readonly activa = computed(() => this._usuario() !== null && this._rol() !== null);
  /** Se incrementa en cada cierre de sesión; los componentes lo observan para limpiar datos. */
  readonly cierres = this._cierres.asReadonly();

  iniciar(usuario: string, rol: Rol): void {
    this._usuario.set(usuario);
    this._rol.set(rol);
  }

  cerrar(): void {
    this._usuario.set(null);
    this._rol.set(null);
    this._cierres.update((n) => n + 1);
  }
}
