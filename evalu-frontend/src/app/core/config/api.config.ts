import { InjectionToken } from '@angular/core';

/** URL base de la API del backend. Se inyecta en los servicios HTTP; no hardcodear URLs. */
export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL', {
  providedIn: 'root',
  factory: () => 'http://localhost:8080/api/v1',
});
