import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { AuthService } from '../../core/services/auth.service';
import { LoginComponent } from './login.component';

describe('LoginComponent', () => {
  let auth: { login: jasmine.Spy };
  let navigate: jasmine.Spy;

  const create = () => {
    const fixture = TestBed.createComponent(LoginComponent);
    fixture.detectChanges();
    return fixture;
  };

  beforeEach(() => {
    auth = { login: jasmine.createSpy('login').and.returnValue(of(undefined)) };
    TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });
    navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
  });

  it('no envía el formulario sin clave', () => {
    const component = create().componentInstance;

    component['submit']();

    expect(auth.login).not.toHaveBeenCalled();
    expect(component['form'].touched).toBe(true);
  });

  it('inicia sesión y navega al inicio', () => {
    const component = create().componentInstance;
    component['form'].setValue({ apiKey: 'clave-valida' });

    component['submit']();

    expect(auth.login).toHaveBeenCalledWith('clave-valida');
    expect(navigate).toHaveBeenCalledWith(['/']);
    expect(component['submitting']()).toBe(false);
  });

  it('muestra el error del servidor y limpia la clave si el login falla', () => {
    auth.login.and.returnValue(
      throwError(() => new HttpErrorResponse({ status: 401, error: { detail: 'Credenciales inválidas o ausentes' } })),
    );
    const fixture = create();
    fixture.componentInstance['form'].setValue({ apiKey: 'mala' });

    fixture.componentInstance['submit']();
    fixture.detectChanges();

    expect(fixture.componentInstance['form'].controls.apiKey.value).toBe('');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Credenciales inválidas');
    expect(navigate).not.toHaveBeenCalled();
  });

  it('muestra el mensaje de límite de intentos', () => {
    auth.login.and.returnValue(
      throwError(() => new HttpErrorResponse({ status: 429, error: { detail: 'Demasiadas peticiones, espere' } })),
    );
    const fixture = create();
    fixture.componentInstance['form'].setValue({ apiKey: 'x' });

    fixture.componentInstance['submit']();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Demasiadas peticiones');
  });

  it('el campo de clave es de tipo password', () => {
    const fixture = create();

    expect((fixture.nativeElement as HTMLElement).querySelector('input')?.getAttribute('type')).toBe('password');
  });
});
