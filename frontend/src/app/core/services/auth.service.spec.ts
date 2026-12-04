import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  const base = `${environment.apiBaseUrl}/auth`;
  let service: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('inicia sesión enviando la clave y marca al usuario como autenticado', () => {
    service.login('mi-clave').subscribe();

    const req = http.expectOne(`${base}/login`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ apiKey: 'mi-clave' });
    req.flush(null, { status: 204, statusText: 'No Content' });
    expect(service.authenticated()).toBe(true);
  });

  it('no queda autenticado si el login falla', () => {
    service.login('mala').subscribe({ error: () => undefined });

    http.expectOne(`${base}/login`).flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(service.authenticated()).toBe(false);
  });

  it('consulta la sesión una sola vez y reutiliza el resultado', () => {
    const results: boolean[] = [];
    service.ensureSession().subscribe((valid) => results.push(valid));
    http.expectOne(`${base}/me`).flush(null, { status: 204, statusText: 'No Content' });

    service.ensureSession().subscribe((valid) => results.push(valid));

    expect(results).toEqual([true, true]);
  });

  it('considera inválida la sesión cuando el servidor responde 401', () => {
    let result: boolean | undefined;
    service.checkSession().subscribe((valid) => (result = valid));

    http.expectOne(`${base}/me`).flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(result).toBe(false);
    expect(service.authenticated()).toBe(false);
  });

  it('cierra la sesión aunque el servidor falle', () => {
    service.login('k').subscribe();
    http.expectOne(`${base}/login`).flush(null, { status: 204, statusText: 'No Content' });

    service.logout().subscribe({ error: () => undefined });
    http.expectOne(`${base}/logout`).flush({}, { status: 500, statusText: 'Server Error' });

    expect(service.authenticated()).toBe(false);
  });

  it('permite marcar la sesión como expirada', () => {
    service.login('k').subscribe();
    http.expectOne(`${base}/login`).flush(null, { status: 204, statusText: 'No Content' });

    service.markUnauthenticated();

    expect(service.authenticated()).toBe(false);
  });
});
