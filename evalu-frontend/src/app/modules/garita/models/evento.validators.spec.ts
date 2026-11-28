import { FormControl } from '@angular/forms';
import { aIsoColombia, noFuturoValidator, serialValidator, validarSerial } from './evento.validators';
import { generarUuid } from './uuid';

describe('validaciones espejo del servidor', () => {
  it('acepta los seriales de ejemplo y calcula el dígito verificador', () => {
    expect(validarSerial('PR204811376')).toBeNull();
    expect(validarSerial('PR310077424')).toBeNull();
  });

  it('rechaza dígito verificador inválido con esperado y recibido', () => {
    expect(validarSerial('PR204811529')).toContain('esperado 3, recibido 9');
  });

  it('rechaza formatos inválidos', () => {
    expect(validarSerial('XX204811376')).not.toBeNull();
    expect(validarSerial('PR2048113')).not.toBeNull();
    expect(serialValidator(new FormControl(''))).toEqual({ requerido: jasmine.any(String) });
    expect(serialValidator(new FormControl(' pr204811376 '))).toBeNull();
  });

  it('convierte la hora local a ISO con zona de Colombia', () => {
    expect(aIsoColombia('2026-11-09T16:20')).toBe('2026-11-09T16:20:00-05:00');
    expect(aIsoColombia('2026-11-09T16:20:30')).toBe('2026-11-09T16:20:30-05:00');
  });

  it('rechaza horas futuras más allá de la tolerancia', () => {
    const futuro = new Date(Date.now() - 5 * 3600 * 1000 + 20 * 60 * 1000).toISOString().slice(0, 16);
    const casiAhora = new Date(Date.now() - 5 * 3600 * 1000 + 2 * 60 * 1000).toISOString().slice(0, 16);
    expect(noFuturoValidator(new FormControl(futuro))).toEqual({ futuro: true });
    expect(noFuturoValidator(new FormControl(casiAhora))).toBeNull();
  });

  it('genera UUID v4 distintos', () => {
    const a = generarUuid();
    expect(a).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
    expect(generarUuid()).not.toBe(a);
  });
});
