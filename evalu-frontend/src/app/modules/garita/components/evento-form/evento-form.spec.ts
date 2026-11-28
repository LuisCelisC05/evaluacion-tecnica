import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { httpErrorInterceptor } from '../../../../core/interceptors/http-error.interceptor';
import { sessionInterceptor } from '../../../../core/interceptors/session.interceptor';
import { SessionService } from '../../../../core/services/session.service';
import { RegistrarEventoRequest, RegistroEventoResponse } from '../../models/precinto.model';
import { EventoForm } from './evento-form';

const URL = 'http://localhost:8080/api/v1/precintos/PR204811376/eventos';
const CEDULA = '1094482317';

const respuesta = (duplicado: boolean): RegistroEventoResponse => ({
  duplicado,
  evento: {
    id_evento: 'x', tipo: 'INSTALACION', fecha_hora_evento: '2026-11-09T21:20:00Z', llega_en: '2026-11-09T21:21:00Z',
    origen: 'garita-web', inspector: 'INS-114', placa: 'TKL482', contenedor: 'MSKU4821736',
    cedula_conductor: '******2317', resultado: null, observacion: null,
  },
});

describe('EventoForm', () => {
  let fixture: ComponentFixture<EventoForm>;
  let component: EventoForm;
  let http: HttpTestingController;
  let session: SessionService;

  const llenarInstalacion = () => {
    component.form.patchValue({ tipo: 'INSTALACION', placa: 'TKL482', contenedor: 'MSKU4821736', cedula_conductor: CEDULA });
    fixture.detectChanges();
  };
  const el = (id: string) => fixture.nativeElement.querySelector(`#${id}`) as HTMLInputElement;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [EventoForm],
      providers: [provideHttpClient(withInterceptors([sessionInterceptor, httpErrorInterceptor])), provideHttpClientTesting()],
    });
    session = TestBed.inject(SessionService);
    session.iniciar('INS-114', 'INSPECTOR');
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(EventoForm);
    fixture.componentRef.setInput('serial', 'PR204811376');
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('valida placa, contenedor y cédula como el servidor', () => {
    component.form.patchValue({ placa: 'tkl48', contenedor: 'MSKU1', cedula_conductor: '123' });
    const c = component.form.controls;
    expect(c.placa.errors?.['pattern']).toBeTruthy();
    expect(c.contenedor.errors?.['pattern']).toBeTruthy();
    expect(c.cedula_conductor.errors?.['pattern']).toBeTruthy();
    component.form.patchValue({ placa: 'TKL482', contenedor: 'MSKU4821736', cedula_conductor: CEDULA });
    expect(c.placa.valid && c.contenedor.valid && c.cedula_conductor.valid).toBeTrue();
  });

  it('aplica las reglas condicionales de resultado y observación', () => {
    const c = component.form.controls;
    c.tipo.setValue('INSTALACION');
    expect(c.resultado.disabled).toBeTrue();
    c.tipo.setValue('VERIFICACION');
    expect(c.resultado.enabled).toBeTrue();
    expect(c.resultado.errors?.['required']).toBeTruthy();
    c.resultado.setValue('VIOLENTADO');
    expect(c.observacion.errors?.['obsRequerida']).toBeTrue();
    c.observacion.setValue('Marcas de corte');
    expect(c.observacion.valid).toBeTrue();
  });

  it('muestra el error junto al campo y en el resumen si falta la observación en VIOLENTADO', () => {
    component.form.patchValue({ tipo: 'VERIFICACION', placa: 'TKL482', contenedor: 'MSKU4821736', cedula_conductor: CEDULA, resultado: 'VIOLENTADO' });
    component.enviar();
    fixture.detectChanges();
    http.expectNone(URL);
    expect(el('observacion-error').textContent).toContain('obligatoria');
    expect(el('observacion').getAttribute('aria-invalid')).toBe('true');
    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain('Observación');
  });

  it('reutiliza el mismo id_evento al reintentar tras un fallo de red y conserva lo diligenciado', () => {
    llenarInstalacion();
    component.enviar();
    const primero = http.expectOne(URL);
    const id = (primero.request.body as RegistrarEventoRequest).id_evento;
    primero.error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(component.fallaRed()).toBeTrue();
    expect(component.form.controls.cedula_conductor.value).toBe(CEDULA);
    expect(fixture.nativeElement.querySelector('button[type="submit"]').textContent).toContain('Reintentar');

    component.enviar();
    const segundo = http.expectOne(URL);
    expect((segundo.request.body as RegistrarEventoRequest).id_evento).toBe(id);
    segundo.flush(respuesta(false), { status: 201, statusText: 'Created' });
    expect(component.idEventoActual()).not.toBe(id);
  });

  it('bloquea el envío mientras hay uno en curso (evita doble clic)', () => {
    llenarInstalacion();
    component.enviar();
    component.enviar();
    fixture.detectChanges();
    const req = http.expectOne(URL);
    expect(fixture.nativeElement.querySelector('button[type="submit"]').disabled).toBeTrue();
    req.flush(respuesta(false), { status: 201, statusText: 'Created' });
  });

  it('borra la cédula del formulario y del DOM tras un registro exitoso', () => {
    llenarInstalacion();
    expect(el('cedula_conductor').value).toBe(CEDULA);
    component.enviar();
    http.expectOne(URL).flush(respuesta(false), { status: 201, statusText: 'Created' });
    fixture.detectChanges();
    expect(component.form.controls.cedula_conductor.value).toBe('');
    expect(el('cedula_conductor').value).toBe('');
    expect(fixture.nativeElement.textContent).not.toContain(CEDULA);
    expect(fixture.nativeElement.textContent).toContain('Evento registrado correctamente');
  });

  it('informa que el evento ya estaba registrado sin tratarlo como error', () => {
    llenarInstalacion();
    component.enviar();
    http.expectOne(URL).flush(respuesta(true), { status: 200, statusText: 'OK' });
    fixture.detectChanges();
    expect(component.estado()).toContain('ya estaba registrado');
    expect(component.resumen().length).toBe(0);
  });

  it('asigna los errores 422 del servidor a los campos', () => {
    llenarInstalacion();
    component.enviar();
    http.expectOne(URL).flush(
      { timestamp: 't', status: 422, error: 'x', errors: ['placa: debe tener 3 letras mayusculas y 3 digitos'] },
      { status: 422, statusText: 'Unprocessable Content' },
    );
    fixture.detectChanges();
    expect(el('placa-error').textContent).toContain('debe tener 3 letras');
    expect(component.fallaRed()).toBeFalse();
  });

  it('vacía el formulario al cerrar la sesión', () => {
    llenarInstalacion();
    session.cerrar();
    fixture.detectChanges();
    expect(component.form.controls.cedula_conductor.value).toBe('');
    expect(el('cedula_conductor').value).toBe('');
  });

  it('no guarda la cédula en localStorage ni sessionStorage', () => {
    llenarInstalacion();
    component.enviar();
    expect(JSON.stringify(localStorage)).not.toContain(CEDULA);
    expect(JSON.stringify(sessionStorage)).not.toContain(CEDULA);
    http.expectOne(URL).flush(respuesta(false), { status: 201, statusText: 'Created' });
  });
});
