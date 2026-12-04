import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, catchError, finalize, map, of, tap } from 'rxjs';

import { environment } from '../../../environments/environment';

/**
 * Sesión del usuario. La API key se envía una sola vez al iniciar sesión; el navegador guarda
 * una cookie HttpOnly, así que la clave nunca queda en localStorage ni accesible desde JavaScript.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/auth`;
  private checked = false;

  readonly authenticated = signal(false);

  /** Resuelve si hay sesión, consultando al servidor solo la primera vez. */
  ensureSession(): Observable<boolean> {
    return this.checked ? of(this.authenticated()) : this.checkSession();
  }

  /** Consulta al servidor si la cookie de sesión sigue siendo válida. */
  checkSession(): Observable<boolean> {
    return this.http.get<void>(`${this.baseUrl}/me`).pipe(
      map(() => true),
      catchError(() => of(false)),
      tap((valid) => this.setState(valid)),
    );
  }

  login(apiKey: string): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/login`, { apiKey }).pipe(tap(() => this.setState(true)));
  }

  logout(): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/logout`, {}).pipe(finalize(() => this.setState(false)));
  }

  /** Marca la sesión como expirada (por ejemplo, tras recibir un 401). */
  markUnauthenticated(): void {
    this.setState(false);
  }

  private setState(authenticated: boolean): void {
    this.checked = true;
    this.authenticated.set(authenticated);
  }
}
