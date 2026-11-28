import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { API_BASE_URL } from '../config/api.config';
import { SessionService } from '../services/session.service';

/** Añade los encabezados simulados X-Usuario y X-Rol a las llamadas a la API. */
export const sessionInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(SessionService);
  const usuario = session.usuario();
  const rol = session.rol();
  if (!req.url.startsWith(inject(API_BASE_URL)) || usuario === null || rol === null) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { 'X-Usuario': usuario, 'X-Rol': rol } }));
};
