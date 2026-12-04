import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { Observable, of } from 'rxjs';

import { AuthService } from '../services/auth.service';
import { authGuard } from './auth.guard';

describe('authGuard', () => {
  const run = (): Observable<boolean | UrlTree> =>
    TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
    ) as Observable<boolean | UrlTree>;

  const configure = (valid: boolean) =>
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthService, useValue: { ensureSession: () => of(valid) } }],
    });

  it('permite el acceso con una sesión válida', (done) => {
    configure(true);

    run().subscribe((result) => {
      expect(result).toBe(true);
      done();
    });
  });

  it('redirige al login cuando no hay sesión', (done) => {
    configure(false);

    run().subscribe((result) => {
      expect(result instanceof UrlTree).toBe(true);
      expect(TestBed.inject(Router).serializeUrl(result as UrlTree)).toBe('/login');
      done();
    });
  });
});
