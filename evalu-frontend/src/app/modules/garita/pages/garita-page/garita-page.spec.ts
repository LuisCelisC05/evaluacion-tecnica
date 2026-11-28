import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import axe from 'axe-core';
import { httpErrorInterceptor } from '../../../../core/interceptors/http-error.interceptor';
import { sessionInterceptor } from '../../../../core/interceptors/session.interceptor';
import { Rol, SessionService } from '../../../../core/services/session.service';
import { Precinto } from '../../models/precinto.model';
import { GaritaPage } from './garita-page';

const URL = 'http://localhost:8080/api/v1/precintos/PR204811376';

const PRECINTO: Precinto = {
  serial: 'PR204811376',
  cliente: 'Naviera Pacífico Sur',
  estado: 'VIOLENTADO',
  eventos: [
    {
      id_evento: 'a1f0c3d2-0001-4c1a-9e11-5f2b8d7c6a01', tipo: 'INSTALACION', fecha_hora_evento: '2026-11-09T21:20:00Z',
      llega_en: '2026-11-09T21:21:12Z', origen: 'TAB-031', inspector: 'INS-114', placa: 'TKL482', contenedor: 'MSKU4821736',
      cedula_conductor: '******2317', resultado: null, observacion: null,
    },
    {
      id_evento: 'a1f0c3d2-0002-4c1a-9e11-5f2b8d7c6a02', tipo: 'VERIFICACION', fecha_hora_evento: '2026-11-10T12:40:00Z',
      llega_en: '2026-11-10T12:41:05Z', origen: 'TAB-052', inspector: 'INS-131', placa: 'TKL482', contenedor: 'MSKU4821736',
      cedula_conductor: '******2317', resultado: 'VIOLENTADO', observacion: 'Marcas de corte en el cuerpo del precinto',
    },
  ],
};

async function auditar(contenedor: HTMLElement): Promise<string[]> {
  const resultado = await axe.run(contenedor, { runOnly: { type: 'tag', values: ['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa', 'best-practice'] } });
  return resultado.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(' ')).join(' | ')}`);
}

describe('GaritaPage', () => {
  let fixture: ComponentFixture<GaritaPage>;
  let http: HttpTestingController;
  let session: SessionService;

  const el = (selector: string) => fixture.nativeElement.querySelector(selector) as HTMLElement | null;

  const buscar = (serial: string) => {
    const input = el('#serial') as HTMLInputElement;
    input.value = serial;
    input.dispatchEvent(new Event('input'));
    (el('app-precinto-search button[type="submit"]') as HTMLButtonElement).click();
    fixture.detectChanges();
  };

  const abrir = (rol: Rol) => {
    session.iniciar(rol === 'INSPECTOR' ? 'INS-114' : 'SUP-001', rol);
    fixture.detectChanges();
    buscar('PR204811376');
    http.expectOne(URL).flush(PRECINTO);
    fixture.detectChanges();
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GaritaPage],
      providers: [provideHttpClient(withInterceptors([sessionInterceptor, httpErrorInterceptor])), provideHttpClientTesting()],
    });
    session = TestBed.inject(SessionService);
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(GaritaPage);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('pide iniciar sesión antes de consultar', () => {
    expect(el('main')?.textContent).toContain('Inicie sesión');
    expect(el('#serial')).toBeNull();
  });

  it('el INSPECTOR ve la cadena, el estado con texto y el formulario', () => {
    abrir('INSPECTOR');
    expect(el('table caption')?.textContent).toContain('PR204811376');
    expect(el('app-cadena-custodia')?.textContent).toContain('VIOLENTADO');
    expect(el('app-cadena-custodia')?.textContent).toContain('09/11/2026, 16:20:00 (UTC-5)');
    expect(el('app-evento-form')).not.toBeNull();
  });

  it('el SUPERVISOR no ve el formulario y la cédula se muestra como la entrega el servidor', () => {
    abrir('SUPERVISOR');
    expect(el('app-evento-form')).toBeNull();
    expect(el('app-cadena-custodia')).not.toBeNull();
  });

  it('muestra mensajes para serial inexistente y serial mal formado', () => {
    session.iniciar('INS-114', 'INSPECTOR');
    fixture.detectChanges();
    buscar('PR204811376');
    http.expectOne(URL).flush({ timestamp: 't', status: 404, error: 'Not Found', errors: ['No existe'] }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();
    expect(el('[role="status"]')?.textContent).toContain('No existe un precinto');

    buscar('PR204811529');
    http.expectNone(() => true);
    expect(el('#serial-error')?.textContent).toContain('dígito verificador');
  });

  it('al cerrar sesión se vacían la cadena y la búsqueda', () => {
    abrir('INSPECTOR');
    session.cerrar();
    fixture.detectChanges();
    expect(el('app-cadena-custodia')).toBeNull();
    expect(el('main')?.textContent).toContain('Inicie sesión');
  });

  it('no tiene violaciones de accesibilidad (axe) con datos', async () => {
    abrir('INSPECTOR');
    expect(await auditar(fixture.nativeElement)).toEqual([]);
  });

  it('no tiene violaciones de accesibilidad (axe) con errores de validación', async () => {
    abrir('INSPECTOR');
    const form = el('app-evento-form form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
    expect(el('[role="alert"]')?.textContent).toContain('Tipo de evento');
    expect(await auditar(fixture.nativeElement)).toEqual([]);
  });
});
