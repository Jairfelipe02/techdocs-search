import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { AppComponent } from './app.component';
import { AuthService } from './core/services/auth.service';
import { RealtimeService } from './core/services/realtime.service';
import { ToastService } from './core/services/toast.service';

describe('AppComponent', () => {
  let authenticated: ReturnType<typeof signal<boolean>>;
  let auth: { authenticated: ReturnType<typeof signal<boolean>>; logout: jasmine.Spy };
  let realtime: { connected: ReturnType<typeof signal<boolean>>; connect: jasmine.Spy; disconnect: jasmine.Spy };
  let navigate: jasmine.Spy;

  const html = (fixture: { nativeElement: unknown }) => (fixture.nativeElement as HTMLElement).textContent ?? '';

  beforeEach(() => {
    authenticated = signal(true);
    auth = { authenticated, logout: jasmine.createSpy('logout').and.returnValue(of(undefined)) };
    realtime = {
      connected: signal(true),
      connect: jasmine.createSpy('connect'),
      disconnect: jasmine.createSpy('disconnect'),
    };
    TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [
        provideRouter([]),
        { provide: RealtimeService, useValue: realtime },
        { provide: AuthService, useValue: auth },
      ],
    });
    navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
  });

  it('abre las notificaciones en tiempo real solo con sesión activa', () => {
    const fixture = TestBed.createComponent(AppComponent);
    fixture.detectChanges();

    expect(realtime.connect).toHaveBeenCalled();
    expect(realtime.disconnect).not.toHaveBeenCalled();
  });

  it('cierra las notificaciones cuando no hay sesión y oculta la navegación', () => {
    authenticated.set(false);
    const fixture = TestBed.createComponent(AppComponent);
    fixture.detectChanges();

    expect(realtime.connect).not.toHaveBeenCalled();
    expect(realtime.disconnect).toHaveBeenCalled();
    expect(html(fixture)).not.toContain('Cargar');
  });

  it('muestra navegación, estado de conexión y notificaciones con sesión activa', () => {
    const fixture = TestBed.createComponent(AppComponent);
    TestBed.inject(ToastService).show('success', 'Documento listo');
    fixture.detectChanges();

    expect(html(fixture)).toContain('Cargar');
    expect(html(fixture)).toContain('En vivo');
    expect(html(fixture)).toContain('Documento listo');
  });

  it('cierra la conexión al destruir el componente', () => {
    const fixture = TestBed.createComponent(AppComponent);
    fixture.detectChanges();
    realtime.disconnect.calls.reset();

    fixture.destroy();

    expect(realtime.disconnect).toHaveBeenCalledTimes(1);
  });

  it('al salir cierra la sesión y lleva al login', () => {
    const fixture = TestBed.createComponent(AppComponent);
    fixture.detectChanges();

    fixture.componentInstance['logout']();

    expect(auth.logout).toHaveBeenCalled();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('lleva al login aunque falle el cierre de sesión en el servidor', () => {
    auth.logout.and.returnValue(throwError(() => new Error('fail')));
    const fixture = TestBed.createComponent(AppComponent);
    fixture.detectChanges();

    fixture.componentInstance['logout']();

    expect(navigate).toHaveBeenCalledWith(['/login']);
  });
});
