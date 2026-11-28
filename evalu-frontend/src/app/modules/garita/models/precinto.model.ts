/** Modelos que espejan los DTO del backend (nombres tal como viajan en el JSON). */

export type TipoEvento = 'INSTALACION' | 'VERIFICACION' | 'RETIRO';
export type ResultadoEvento = 'INTEGRO' | 'VIOLENTADO';
export type EstadoPrecinto = 'ASIGNADO' | 'INSTALADO' | 'VERIFICADO' | 'VIOLENTADO' | 'RETIRADO';

export interface EventoCustodia {
  id_evento: string;
  tipo: TipoEvento;
  fecha_hora_evento: string;
  llega_en: string;
  origen: string;
  inspector: string;
  placa: string;
  contenedor: string;
  /** Tal como la entrega el servidor: el servidor decide la máscara según el rol. */
  cedula_conductor: string;
  resultado: ResultadoEvento | null;
  observacion: string | null;
}

export interface Precinto {
  serial: string;
  cliente: string;
  estado: EstadoPrecinto;
  eventos: EventoCustodia[];
}

export interface RegistrarEventoRequest {
  id_evento: string;
  tipo: TipoEvento;
  fecha_hora_evento: string;
  origen: string;
  placa: string;
  contenedor: string;
  cedula_conductor: string;
  resultado: ResultadoEvento | null;
  observacion: string | null;
}

export interface RegistroEventoResponse {
  duplicado: boolean;
  evento: EventoCustodia;
}
