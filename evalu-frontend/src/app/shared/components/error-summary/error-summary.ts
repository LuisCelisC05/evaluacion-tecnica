import { ChangeDetectionStrategy, Component, ElementRef, Injector, afterNextRender, inject, input, viewChild } from '@angular/core';

export interface ErrorItem {
  /** Id del campo al que enlaza el mensaje; null si el error no pertenece a un campo. */
  id: string | null;
  mensaje: string;
}

/** Resumen de errores genérico: anuncia con role="alert" y enlaza a cada campo. */
@Component({
  selector: 'app-error-summary',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      #resumen
      role="alert"
      tabindex="-1"
      [class.hidden]="errores().length === 0"
      class="rounded border-2 border-red-700 bg-red-50 p-3 text-red-900"
    >
      @if (errores().length > 0) {
        <h3 class="font-semibold">{{ titulo() }}</h3>
        <ul class="mt-1 list-disc pl-5">
          @for (e of errores(); track $index) {
            <li>
              @if (e.id; as id) {
                <a [href]="'#' + id" class="underline" (click)="ir($event, id)">{{ e.mensaje }}</a>
              } @else {
                {{ e.mensaje }}
              }
            </li>
          }
        </ul>
      }
    </div>
  `,
})
export class ErrorSummary {
  readonly errores = input.required<ErrorItem[]>();
  readonly titulo = input('Revise los siguientes errores');

  private readonly resumen = viewChild<ElementRef<HTMLElement>>('resumen');
  private readonly injector = inject(Injector);

  /** Mueve el foco al resumen cuando termine el siguiente ciclo de renderizado. */
  enfocar(): void {
    afterNextRender(() => this.resumen()?.nativeElement.focus(), { injector: this.injector });
  }

  protected ir(evento: Event, id: string): void {
    evento.preventDefault();
    document.getElementById(id)?.focus();
  }
}
