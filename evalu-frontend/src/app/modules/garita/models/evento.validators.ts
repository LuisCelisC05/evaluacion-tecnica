import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** Expresiones espejo de las del backend (sección de validaciones del contrato). */
export const PLACA_RE = /^[A-Z]{3}[0-9]{3}$/;
export const CONTENEDOR_RE = /^[A-Z]{4}[0-9]{7}$/;
export const CEDULA_RE = /^[0-9]{6,10}$/;
export const ORIGEN_RE = /^(TAB-[0-9]{3}|garita-web)$/;
export const MAX_OBSERVACION = 500;
/** Tolerancia de hora futura aceptada por el servidor (regla 4). */
export const TOLERANCIA_FUTURO_MS = 5 * 60 * 1000;

const SERIAL_FORMATO_RE = /^PR[0-9]{9}$/;

/** Mensaje de error del serial o null si es válido (formato PR + 8 dígitos + dígito verificador). */
export function validarSerial(valor: string): string | null {
  if (!SERIAL_FORMATO_RE.test(valor)) {
    return 'Use el formato PR seguido de 9 dígitos, por ejemplo PR204811376.';
  }
  const suma = valor
    .slice(2, 10)
    .split('')
    .reduce((acc, d) => acc + Number(d), 0);
  const esperado = suma % 10;
  const recibido = Number(valor[10]);
  return esperado === recibido
    ? null
    : `El dígito verificador no es válido (esperado ${esperado}, recibido ${recibido}).`;
}

export const serialValidator: ValidatorFn = (c: AbstractControl): ValidationErrors | null => {
  const valor = String(c.value ?? '').trim().toUpperCase();
  if (valor === '') {
    return { requerido: 'Escriba el serial del precinto.' };
  }
  const mensaje = validarSerial(valor);
  return mensaje ? { serial: mensaje } : null;
};

/** Convierte el valor de datetime-local (hora de Colombia, UTC-5) a ISO 8601 con zona. */
export function aIsoColombia(valor: string): string {
  const conSegundos = valor.length === 16 ? `${valor}:00` : valor;
  return `${conSegundos}-05:00`;
}

export const noFuturoValidator: ValidatorFn = (c) => {
  const valor = String(c.value ?? '');
  if (valor === '') {
    return null;
  }
  const ms = Date.parse(aIsoColombia(valor));
  if (Number.isNaN(ms)) {
    return { fechaInvalida: true };
  }
  return ms > Date.now() + TOLERANCIA_FUTURO_MS ? { futuro: true } : null;
};

/** Observación obligatoria si el resultado es VIOLENTADO (lee el control hermano `resultado`). */
export const observacionSegunResultado: ValidatorFn = (c) => {
  const resultado = c.parent?.get('resultado')?.value;
  const observacion = String(c.value ?? '').trim();
  return resultado === 'VIOLENTADO' && observacion === '' ? { obsRequerida: true } : null;
};
