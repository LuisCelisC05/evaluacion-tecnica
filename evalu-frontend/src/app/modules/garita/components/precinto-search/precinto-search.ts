import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { serialValidator } from '../../models/evento.validators';

/** Búsqueda por serial con la misma validación (formato y dígito verificador) que el servidor. */
@Component({
  selector: 'app-precinto-search',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule],
  template: `
    <form (submit)="enviar($event)" novalidate autocomplete="off" class="flex flex-col gap-2">
      <label for="serial" class="font-medium text-slate-900">Serial del precinto</label>
      <p id="serial-ayuda" class="text-sm text-slate-700">
        Formato PR, 8 dígitos y un dígito verificador. Ejemplo: PR204811376.
      </p>
      <div class="flex flex-wrap items-start gap-2">
        <input
          id="serial"
          type="text"
          [formControl]="control"
          autocomplete="off"
          autocapitalize="characters"
          spellcheck="false"
          maxlength="11"
          [attr.aria-invalid]="mostrarError() ? 'true' : null"
          [attr.aria-describedby]="mostrarError() ? 'serial-ayuda serial-error' : 'serial-ayuda'"
          class="min-h-10 w-56 rounded border border-slate-500 px-3 py-2 uppercase"
        />
        <button
          type="submit"
          [disabled]="cargando()"
          class="min-h-10 min-w-10 rounded bg-blue-800 px-4 py-2 font-medium text-white hover:bg-blue-900 disabled:cursor-not-allowed disabled:bg-slate-600"
        >
          {{ cargando() ? 'Buscando…' : 'Buscar' }}
        </button>
      </div>
      @if (mostrarError()) {
        <p id="serial-error" class="text-sm font-medium text-red-700">
          Error: {{ mensajeError() }}
        </p>
      }
    </form>
  `,
})
export class PrecintoSearch {
  readonly cargando = input(false);
  readonly buscar = output<string>();

  readonly control = new FormControl('', { nonNullable: true, validators: [serialValidator] });
  private readonly intentado = signal(false);

  mostrarError(): boolean {
    return this.control.invalid && (this.control.touched || this.intentado());
  }

  mensajeError(): string {
    const errores = this.control.errors;
    return String(errores?.['requerido'] ?? errores?.['serial'] ?? '');
  }

  enviar(evento?: Event): void {
    evento?.preventDefault();
    this.intentado.set(true);
    this.control.markAsTouched();
    if (this.control.invalid) {
      return;
    }
    this.buscar.emit(this.control.value.trim().toUpperCase());
  }
}
