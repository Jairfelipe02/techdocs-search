import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { environment } from '../../../environments/environment';
import { AuthService } from '../services/auth.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  const api = `${environment.apiBaseUrl}/documents`;
  let http: HttpClient;
  let controller: HttpTestingController;
  let auth: { markUnauthenticated: jasmine.Spy };
  let navigate: jasmine.Spy;

  beforeEach(() => {
    auth = { markUnauthenticated: jasmine.createSpy('markUnauthenticated') };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: auth },
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
    navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
  });

  afterEach(() => controller.verify());

  it('envía la cookie de sesión y la cabecera anti-CSRF a la API', () => {
    http.get(api).subscribe();

    const req = controller.expectOne(api);
    expect(req.request.withCredentials).toBe(true);
    expect(req.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    req.flush({});
  });

  it('no toca las peticiones a otros orígenes', () => {
    http.get('https://otro.example/datos').subscribe();

    const req = controller.expectOne('https://otro.example/datos');
    expect(req.request.withCredentials).toBe(false);
    expect(req.request.headers.has('X-Requested-With')).toBe(false);
    req.flush({});
  });

  it('ante un 401 limpia la sesión y redirige al login', () => {
    http.get(api).subscribe({ error: () => undefined });

    controller.expectOne(api).flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(auth.markUnauthenticated).toHaveBeenCalled();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('no redirige cuando el 401 viene de las rutas de autenticación', () => {
    http.post(`${environment.apiBaseUrl}/auth/login`, {}).subscribe({ error: () => undefined });

    controller.expectOne(`${environment.apiBaseUrl}/auth/login`).flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(auth.markUnauthenticated).not.toHaveBeenCalled();
    expect(navigate).not.toHaveBeenCalled();
  });

  it('propaga otros errores sin tocar la sesión', () => {
    let status = 0;
    http.get(api).subscribe({ error: (e: { status: number }) => (status = e.status) });

    controller.expectOne(api).flush({}, { status: 500, statusText: 'Server Error' });

    expect(status).toBe(500);
    expect(auth.markUnauthenticated).not.toHaveBeenCalled();
  });
});
