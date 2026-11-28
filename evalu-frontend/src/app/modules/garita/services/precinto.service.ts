import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api.config';
import { Precinto, RegistrarEventoRequest, RegistroEventoResponse } from '../models/precinto.model';

@Injectable({ providedIn: 'root' })
export class PrecintoService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${inject(API_BASE_URL)}/precintos`;

  buscar(serial: string): Observable<Precinto> {
    return this.http.get<Precinto>(`${this.baseUrl}/${encodeURIComponent(serial)}`);
  }

  registrarEvento(serial: string, body: RegistrarEventoRequest): Observable<RegistroEventoResponse> {
    return this.http.post<RegistroEventoResponse>(
      `${this.baseUrl}/${encodeURIComponent(serial)}/eventos`,
      body,
    );
  }
}
