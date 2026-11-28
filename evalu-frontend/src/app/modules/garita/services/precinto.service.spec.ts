import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { sessionInterceptor } from '../../../core/interceptors/session.interceptor';
import { SessionService } from '../../../core/services/session.service';
import { RegistrarEventoRequest } from '../models/precinto.model';
import { PrecintoService } from './precinto.service';

describe('PrecintoService', () => {
  let service: PrecintoService;
  let http: HttpTestingController;
  let session: SessionService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([sessionInterceptor])), provideHttpClientTesting()],
    });
    service = TestBed.inject(PrecintoService);
    http = TestBed.inject(HttpTestingController);
    session = TestBed.inject(SessionService);
    session.iniciar('INS-114', 'INSPECTOR');
  });

  afterEach(() => http.verify());

  it('consulta por serial con los encabezados simulados', () => {
    service.buscar('PR204811376').subscribe();
    const req = http.expectOne('http://localhost:8080/api/v1/precintos/PR204811376');
    expect(req.request.method).toBe('GET');
    expect(req.request.headers.get('X-Usuario')).toBe('INS-114');
    expect(req.request.headers.get('X-Rol')).toBe('INSPECTOR');
    req.flush({});
  });

  it('codifica el serial en la URL', () => {
    service.buscar('PR 1/2?').subscribe();
    const req = http.expectOne('http://localhost:8080/api/v1/precintos/PR%201%2F2%3F');
    expect(req.request.method).toBe('GET');
    req.flush({});
  });

  it('registra el evento con POST y no pone la cédula en la URL', () => {
    const body: RegistrarEventoRequest = {
      id_evento: 'a1f0c3d2-0001-4c1a-9e11-5f2b8d7c6a01',
      tipo: 'INSTALACION',
      fecha_hora_evento: '2026-11-09T16:20:00-05:00',
      origen: 'garita-web',
      placa: 'TKL482',
      contenedor: 'MSKU4821736',
      cedula_conductor: '1094482317',
      resultado: null,
      observacion: null,
    };
    service.registrarEvento('PR204811376', body).subscribe();
    const req = http.expectOne((r) => r.method === 'POST');
    expect(req.request.url).toBe('http://localhost:8080/api/v1/precintos/PR204811376/eventos');
    expect(req.request.urlWithParams).not.toContain('1094482317');
    expect(req.request.body).toEqual(body);
    req.flush({});
  });

  it('no envía encabezados sin sesión', () => {
    session.cerrar();
    service.buscar('PR204811376').subscribe();
    const req = http.expectOne('http://localhost:8080/api/v1/precintos/PR204811376');
    expect(req.request.headers.has('X-Usuario')).toBeFalse();
    req.flush({});
  });
});
