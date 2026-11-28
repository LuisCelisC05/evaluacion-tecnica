import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';

/** Forma del error devuelto por el backend (ErrorResponseDTO). */
export interface ApiError {
  timestamp: string;
  status: number;
  error: string;
  errors: string[];
}

/** Normaliza los errores HTTP: el componente recibe siempre un ApiError con mensajes legibles. */
export const httpErrorInterceptor: HttpInterceptorFn = (req, next) =>
  next(req).pipe(
    catchError((err: HttpErrorResponse) => {
      const body = err.error as Partial<ApiError> | null;
      const apiError: ApiError = {
        timestamp: body?.timestamp ?? new Date().toISOString(),
        status: err.status,
        error: body?.error ?? err.statusText,
        errors: body?.errors ?? ['No fue posible comunicarse con el servidor.'],
      };
      return throwError(() => apiError);
    }),
  );
