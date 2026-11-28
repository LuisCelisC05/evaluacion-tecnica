import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { EstadoPrecinto, Precinto } from '../../models/precinto.model';

const FORMATO_COLOMBIA = new Intl.DateTimeFormat('es-CO', {
  timeZone: 'America/Bogota',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
  hour12: false,
});

/** Hora de Colombia (UTC-5) con la zona explícita. */
export function formatearHoraColombia(iso: string): string {
  return `${FORMATO_COLOMBIA.format(new Date(iso))} (UTC-5)`;
}

const CLASES_ESTADO: Record<EstadoPrecinto, string> = {
  ASIGNADO: 'bg-slate-200 text-slate-900',
  INSTALADO: 'bg-blue-100 text-blue-900',
  VERIFICADO: 'bg-green-100 text-green-900',
  VIOLENTADO: 'bg-red-100 text-red-900',
  RETIRADO: 'bg-slate-300 text-slate-900',
};

/** Estado y tabla accesible de la cadena de custodia, en orden de hora del evento. */
@Component({
  selector: 'app-cadena-custodia',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <dl class="mb-4 grid gap-x-6 gap-y-1 sm:grid-cols-[max-content_1fr]">
      <dt class="font-medium text-slate-900">Serial</dt>
      <dd>{{ precinto().serial }}</dd>
      <dt class="font-medium text-slate-900">Cliente</dt>
      <dd>{{ precinto().cliente }}</dd>
      <dt class="font-medium text-slate-900">Estado</dt>
      <dd>
        <span class="inline-block rounded px-2 py-0.5 font-semibold" [class]="clasesEstado()">
          {{ precinto().estado }}
        </span>
      </dd>
    </dl>
    @if (precinto().eventos.length === 0) {
      <p>Este precinto aún no tiene eventos registrados.</p>
    } @else {
      <div
        class="overflow-x-auto"
        role="region"
        aria-labelledby="cadena-caption"
        tabindex="0"
      >
        <table class="w-full min-w-[56rem] border-collapse text-left text-sm">
          <caption id="cadena-caption" class="mb-2 text-left font-medium text-slate-900">
            Eventos de custodia del precinto {{ precinto().serial }}, en orden de la hora del
            evento. Las horas están en hora de Colombia (UTC-5).
          </caption>
          <thead class="bg-slate-100">
            <tr>
              <th scope="col" class="border border-slate-400 p-2">Hora del evento</th>
              <th scope="col" class="border border-slate-400 p-2">Tipo</th>
              <th scope="col" class="border border-slate-400 p-2">Resultado</th>
              <th scope="col" class="border border-slate-400 p-2">Origen</th>
              <th scope="col" class="border border-slate-400 p-2">Inspector</th>
              <th scope="col" class="border border-slate-400 p-2">Placa</th>
              <th scope="col" class="border border-slate-400 p-2">Contenedor</th>
              <th scope="col" class="border border-slate-400 p-2">Cédula del conductor</th>
              <th scope="col" class="border border-slate-400 p-2">Observación</th>
              <th scope="col" class="border border-slate-400 p-2">Llegada al servidor</th>
            </tr>
          </thead>
          <tbody>
            @for (e of precinto().eventos; track e.id_evento) {
              <tr>
                <th scope="row" class="border border-slate-400 p-2 font-normal">
                  <time [attr.datetime]="e.fecha_hora_evento">{{ hora(e.fecha_hora_evento) }}</time>
                </th>
                <td class="border border-slate-400 p-2">{{ e.tipo }}</td>
                <td class="border border-slate-400 p-2">{{ e.resultado ?? 'No aplica' }}</td>
                <td class="border border-slate-400 p-2">{{ e.origen }}</td>
                <td class="border border-slate-400 p-2">{{ e.inspector }}</td>
                <td class="border border-slate-400 p-2">{{ e.placa }}</td>
                <td class="border border-slate-400 p-2">{{ e.contenedor }}</td>
                <td class="border border-slate-400 p-2">{{ e.cedula_conductor }}</td>
                <td class="border border-slate-400 p-2">{{ e.observacion ?? '—' }}</td>
                <td class="border border-slate-400 p-2">
                  <time [attr.datetime]="e.llega_en">{{ hora(e.llega_en) }}</time>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }
  `,
})
export class CadenaCustodia {
  readonly precinto = input.required<Precinto>();

  hora(iso: string): string {
    return formatearHoraColombia(iso);
  }

  clasesEstado(): string {
    return CLASES_ESTADO[this.precinto().estado];
  }
}
