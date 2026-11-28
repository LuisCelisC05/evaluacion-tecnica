import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal, untracked, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiError } from '../../../../core/interceptors/http-error.interceptor';
import { SessionService } from '../../../../core/services/session.service';
import { ErrorItem, ErrorSummary } from '../../../../shared/components/error-summary/error-summary';
import {
  CEDULA_RE,
  CONTENEDOR_RE,
  MAX_OBSERVACION,
  PLACA_RE,
  aIsoColombia,
  noFuturoValidator,
  observacionSegunResultado,
} from '../../models/evento.validators';
import {
  RegistrarEventoRequest,
  RegistroEventoResponse,
  ResultadoEvento,
  TipoEvento,
} from '../../models/precinto.model';
import { generarUuid } from '../../models/uuid';
import { PrecintoService } from '../../services/precinto.service';

const ETIQUETAS: Record<string, string> = {
  tipo: 'Tipo de evento',
  fecha_hora_evento: 'Hora del evento',
  placa: 'Placa',
  contenedor: 'Contenedor',
  cedula_conductor: 'Cédula del conductor',
  resultado: 'Resultado',
  observacion: 'Observación',
};

const MENSAJES_PATRON: Record<string, string> = {
  placa: 'Use 3 letras mayúsculas y 3 dígitos, por ejemplo TKL482.',
  contenedor: 'Use 4 letras mayúsculas y 7 dígitos, por ejemplo MSKU4821736.',
  cedula_conductor: 'Use entre 6 y 10 dígitos, sin puntos ni espacios.',
};

/** Hora actual de Colombia (UTC-5) en el formato de datetime-local. */
function ahoraColombia(): string {
  return new Date(Date.now() - 5 * 60 * 60 * 1000).toISOString().slice(0, 16);
}

/**
 * Formulario de registro de evento. El id_evento se genera una vez por registro y se reutiliza en
 * cada reintento; solo se regenera tras un éxito o al limpiar el formulario.
 */
@Component({
  selector: 'app-evento-form',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, ErrorSummary],
  template: `
    <form [formGroup]="form" (ngSubmit)="enviar()" novalidate autocomplete="off" class="flex max-w-2xl flex-col gap-4">
      <p class="text-sm text-slate-700">
        Registrando sobre el precinto <strong>{{ serial() }}</strong>. Los campos marcados como
        obligatorios deben diligenciarse. El origen se registra como garita-web.
      </p>

      <app-error-summary [errores]="resumen()" titulo="No se pudo registrar el evento" />

      <div class="flex flex-col gap-1">
        <label for="tipo" class="font-medium text-slate-900">Tipo de evento (obligatorio)</label>
        <select id="tipo" formControlName="tipo" aria-required="true" class="min-h-10 rounded border border-slate-500 px-3 py-2"
          [attr.aria-invalid]="invalido('tipo')" [attr.aria-describedby]="descr('tipo')">
          <option value="">Seleccione…</option>
          <option value="INSTALACION">Instalación</option>
          <option value="VERIFICACION">Verificación</option>
          <option value="RETIRO">Retiro</option>
        </select>
        @if (error('tipo'); as msg) { <p id="tipo-error" class="text-sm font-medium text-red-700">Error: {{ msg }}</p> }
      </div>

      <div class="flex flex-col gap-1">
        <label for="fecha_hora_evento" class="font-medium text-slate-900">Hora del evento (obligatorio)</label>
        <p id="fecha_hora_evento-ayuda" class="text-sm text-slate-700">Hora de Colombia (UTC-5). No puede ser futura.</p>
        <input id="fecha_hora_evento" type="datetime-local" formControlName="fecha_hora_evento" aria-required="true"
          class="min-h-10 rounded border border-slate-500 px-3 py-2"
          [attr.aria-invalid]="invalido('fecha_hora_evento')" [attr.aria-describedby]="descr('fecha_hora_evento', true)" />
        @if (error('fecha_hora_evento'); as msg) { <p id="fecha_hora_evento-error" class="text-sm font-medium text-red-700">Error: {{ msg }}</p> }
      </div>

      <div class="flex flex-col gap-1">
        <label for="placa" class="font-medium text-slate-900">Placa (obligatorio)</label>
        <p id="placa-ayuda" class="text-sm text-slate-700">3 letras y 3 dígitos. Ejemplo: TKL482.</p>
        <input id="placa" type="text" formControlName="placa" maxlength="6" autocomplete="off" spellcheck="false" aria-required="true"
          (input)="mayusculas('placa')" class="min-h-10 rounded border border-slate-500 px-3 py-2"
          [attr.aria-invalid]="invalido('placa')" [attr.aria-describedby]="descr('placa', true)" />
        @if (error('placa'); as msg) { <p id="placa-error" class="text-sm font-medium text-red-700">Error: {{ msg }}</p> }
      </div>

      <div class="flex flex-col gap-1">
        <label for="contenedor" class="font-medium text-slate-900">Contenedor (obligatorio)</label>
        <p id="contenedor-ayuda" class="text-sm text-slate-700">4 letras y 7 dígitos. Ejemplo: MSKU4821736.</p>
        <input id="contenedor" type="text" formControlName="contenedor" maxlength="11" autocomplete="off" spellcheck="false" aria-required="true"
          (input)="mayusculas('contenedor')" class="min-h-10 rounded border border-slate-500 px-3 py-2"
          [attr.aria-invalid]="invalido('contenedor')" [attr.aria-describedby]="descr('contenedor', true)" />
        @if (error('contenedor'); as msg) { <p id="contenedor-error" class="text-sm font-medium text-red-700">Error: {{ msg }}</p> }
      </div>

      <div class="flex flex-col gap-1">
        <label for="cedula_conductor" class="font-medium text-slate-900">Cédula del conductor (obligatorio)</label>
        <p id="cedula_conductor-ayuda" class="text-sm text-slate-700">Entre 6 y 10 dígitos. Es un dato personal: se borra al terminar el registro.</p>
        <input id="cedula_conductor" type="text" inputmode="numeric" formControlName="cedula_conductor" maxlength="10"
          autocomplete="off" spellcheck="false" aria-required="true" class="min-h-10 rounded border border-slate-500 px-3 py-2"
          [attr.aria-invalid]="invalido('cedula_conductor')" [attr.aria-describedby]="descr('cedula_conductor', true)" />
        @if (error('cedula_conductor'); as msg) { <p id="cedula_conductor-error" class="text-sm font-medium text-red-700">Error: {{ msg }}</p> }
      </div>

      <div class="flex flex-col gap-1">
        <label for="resultado" class="font-medium text-slate-900">Resultado (obligatorio en verificación y retiro)</label>
        <p id="resultado-ayuda" class="text-sm text-slate-700">No aplica en una instalación.</p>
        <select id="resultado" formControlName="resultado" class="min-h-10 rounded border border-slate-500 px-3 py-2 disabled:bg-slate-100"
          [attr.aria-invalid]="invalido('resultado')" [attr.aria-describedby]="descr('resultado', true)">
          <option value="">Seleccione…</option>
          <option value="INTEGRO">Íntegro</option>
          <option value="VIOLENTADO">Violentado</option>
        </select>
        @if (error('resultado'); as msg) { <p id="resultado-error" class="text-sm font-medium text-red-700">Error: {{ msg }}</p> }
      </div>

      <div class="flex flex-col gap-1">
        <label for="observacion" class="font-medium text-slate-900">Observación</label>
        <p id="observacion-ayuda" class="text-sm text-slate-700">Obligatoria si el resultado es violentado. Máximo 500 caracteres.</p>
        <textarea id="observacion" formControlName="observacion" rows="3" maxlength="500" class="rounded border border-slate-500 px-3 py-2"
          [attr.aria-invalid]="invalido('observacion')" [attr.aria-describedby]="descr('observacion', true)"></textarea>
        @if (error('observacion'); as msg) { <p id="observacion-error" class="text-sm font-medium text-red-700">Error: {{ msg }}</p> }
      </div>

      <div class="flex flex-wrap gap-3">
        <button type="submit" [disabled]="enviando()"
          class="min-h-10 min-w-10 rounded bg-blue-800 px-4 py-2 font-medium text-white hover:bg-blue-900 disabled:cursor-not-allowed disabled:bg-slate-600">
          {{ enviando() ? 'Enviando…' : fallaRed() ? 'Reintentar envío' : 'Registrar evento' }}
        </button>
        <button type="button" (click)="limpiar()" [disabled]="enviando()"
          class="min-h-10 min-w-10 rounded border border-slate-600 px-4 py-2 font-medium text-slate-900 hover:bg-slate-100 disabled:cursor-not-allowed disabled:text-slate-600">
          Limpiar formulario
        </button>
      </div>

      <div role="status" aria-live="polite" class="min-h-6 font-medium text-slate-900">{{ estado() }}</div>
    </form>
  `,
})
export class EventoForm {
  readonly serial = input.required<string>();
  readonly registrado = output<RegistroEventoResponse>();

  private readonly fb = inject(NonNullableFormBuilder);
  private readonly service = inject(PrecintoService);
  private readonly session = inject(SessionService);
  private readonly resumenCmp = viewChild(ErrorSummary);

  readonly form = this.fb.group({
    tipo: this.fb.control<TipoEvento | ''>('', Validators.required),
    fecha_hora_evento: [ahoraColombia(), [Validators.required, noFuturoValidator]],
    placa: ['', [Validators.required, Validators.pattern(PLACA_RE)]],
    contenedor: ['', [Validators.required, Validators.pattern(CONTENEDOR_RE)]],
    cedula_conductor: ['', [Validators.required, Validators.pattern(CEDULA_RE)]],
    resultado: this.fb.control<ResultadoEvento | ''>('', Validators.required),
    observacion: ['', [Validators.maxLength(MAX_OBSERVACION), observacionSegunResultado]],
  });

  readonly enviando = signal(false);
  readonly fallaRed = signal(false);
  readonly estado = signal('');
  readonly resumen = signal<ErrorItem[]>([]);
  private readonly intentado = signal(false);
  private idEvento = generarUuid();
  private cierresVistos = this.session.cierres();

  constructor() {
    this.form.controls.tipo.valueChanges.pipe(takeUntilDestroyed()).subscribe((tipo) => {
      const resultado = this.form.controls.resultado;
      if (tipo === 'INSTALACION') {
        resultado.reset('', { emitEvent: false });
        resultado.disable({ emitEvent: false });
      } else {
        resultado.enable({ emitEvent: false });
      }
      this.form.controls.observacion.updateValueAndValidity({ emitEvent: false });
    });
    this.form.controls.resultado.valueChanges.pipe(takeUntilDestroyed()).subscribe(() =>
      this.form.controls.observacion.updateValueAndValidity({ emitEvent: false }),
    );
    // Al cerrar sesión se vacía el formulario: la cédula no debe quedar en el navegador.
    effect(() => {
      const cierres = this.session.cierres();
      untracked(() => {
        if (cierres !== this.cierresVistos) {
          this.cierresVistos = cierres;
          this.reiniciar();
        }
      });
    });
  }

  /** Identificador del registro en curso (estable entre reintentos). */
  idEventoActual(): string {
    return this.idEvento;
  }

  mayusculas(nombre: 'placa' | 'contenedor'): void {
    const control = this.form.controls[nombre];
    control.setValue(control.value.toUpperCase(), { emitEvent: false });
  }

  invalido(nombre: keyof typeof ETIQUETAS): 'true' | null {
    return this.error(nombre) ? 'true' : null;
  }

  descr(nombre: string, conAyuda = false): string | null {
    const ids = [conAyuda ? `${nombre}-ayuda` : '', this.error(nombre) ? `${nombre}-error` : ''];
    return ids.filter(Boolean).join(' ') || null;
  }

  /** Mensaje de error visible del campo (servidor o cliente) o null. */
  error(nombre: string): string | null {
    const control = this.form.get(nombre);
    if (!control || control.valid || control.disabled || !(control.touched || this.intentado())) {
      return null;
    }
    return this.mensajeDe(nombre, control.errors);
  }

  private mensajeDe(nombre: string, errores: Record<string, unknown> | null): string | null {
    if (!errores) {
      return null;
    }
    if (typeof errores['servidor'] === 'string') {
      return errores['servidor'];
    }
    if (errores['required']) {
      return nombre === 'resultado' ? 'Seleccione el resultado.' : 'Este campo es obligatorio.';
    }
    if (errores['pattern']) {
      return MENSAJES_PATRON[nombre] ?? 'El formato no es válido.';
    }
    if (errores['futuro']) {
      return 'La hora del evento no puede ser posterior a la hora actual.';
    }
    if (errores['fechaInvalida']) {
      return 'Escriba una fecha y hora válidas.';
    }
    if (errores['obsRequerida']) {
      return 'La observación es obligatoria cuando el resultado es violentado.';
    }
    if (errores['maxlength']) {
      return 'La observación no puede superar 500 caracteres.';
    }
    return 'El valor no es válido.';
  }

  enviar(): void {
    if (this.enviando()) {
      return;
    }
    this.intentado.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.resumen.set(this.erroresDeCliente());
      this.resumenCmp()?.enfocar();
      return;
    }
    this.resumen.set([]);
    this.enviando.set(true);
    this.estado.set('Enviando el evento…');
    this.service.registrarEvento(this.serial(), this.construirRequest()).subscribe({
      next: (respuesta) => this.exito(respuesta),
      error: (e: ApiError) => this.fallo(e),
    });
  }

  limpiar(): void {
    this.reiniciar();
  }

  private exito(respuesta: RegistroEventoResponse): void {
    this.reiniciar();
    this.estado.set(
      respuesta.duplicado
        ? 'El evento ya estaba registrado; no se duplicó en la cadena.'
        : 'Evento registrado correctamente.',
    );
    this.registrado.emit(respuesta);
  }

  private fallo(e: ApiError): void {
    this.enviando.set(false);
    this.estado.set('');
    if (e.status === 422) {
      this.fallaRed.set(false);
      this.resumen.set(this.asignarErroresDelServidor(e.errors));
    } else if (e.status === 0 || e.status >= 500) {
      this.fallaRed.set(true);
      this.resumen.set([
        {
          id: null,
          mensaje:
            'No se pudo registrar el evento por un problema de red o del servidor. Lo diligenciado se conservó. ' +
            'Use "Reintentar envío": se enviará con el mismo identificador y no se duplicará.',
        },
      ]);
    } else {
      this.fallaRed.set(false);
      this.resumen.set(e.errors.map((mensaje) => ({ id: null, mensaje })));
    }
    this.resumenCmp()?.enfocar();
  }

  private asignarErroresDelServidor(errores: string[]): ErrorItem[] {
    return errores.map((linea) => {
      const separador = linea.indexOf(': ');
      const campo = separador > 0 ? linea.slice(0, separador) : '';
      const mensaje = separador > 0 ? linea.slice(separador + 2) : linea;
      const control = this.form.get(campo);
      if (!control) {
        return { id: null, mensaje: linea };
      }
      control.setErrors({ ...control.errors, servidor: mensaje });
      control.markAsTouched();
      return { id: campo, mensaje: `${ETIQUETAS[campo]}: ${mensaje}` };
    });
  }

  private erroresDeCliente(): ErrorItem[] {
    return Object.keys(this.form.controls).flatMap((nombre) => {
      const mensaje = this.error(nombre);
      return mensaje ? [{ id: nombre, mensaje: `${ETIQUETAS[nombre]}: ${mensaje}` }] : [];
    });
  }

  private construirRequest(): RegistrarEventoRequest {
    const v = this.form.getRawValue();
    return {
      id_evento: this.idEvento,
      tipo: v.tipo as TipoEvento,
      fecha_hora_evento: aIsoColombia(v.fecha_hora_evento),
      origen: 'garita-web',
      placa: v.placa,
      contenedor: v.contenedor,
      cedula_conductor: v.cedula_conductor,
      resultado: v.tipo === 'INSTALACION' || v.resultado === '' ? null : v.resultado,
      observacion: v.observacion.trim() === '' ? null : v.observacion.trim(),
    };
  }

  /** Deja el formulario como nuevo: sin cédula en memoria visible ni en el DOM, con id_evento nuevo. */
  private reiniciar(): void {
    this.form.controls.resultado.enable({ emitEvent: false });
    this.form.reset({
      tipo: '',
      fecha_hora_evento: ahoraColombia(),
      placa: '',
      contenedor: '',
      cedula_conductor: '',
      resultado: '',
      observacion: '',
    });
    this.intentado.set(false);
    this.enviando.set(false);
    this.fallaRed.set(false);
    this.resumen.set([]);
    this.estado.set('');
    this.idEvento = generarUuid();
  }
}
