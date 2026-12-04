import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AuthService } from '../services/auth.service';

const AUTH_PATH = '/auth/';
const CSRF_HEADER = 'X-Requested-With';
const CSRF_VALUE = 'XMLHttpRequest';
const UNAUTHORIZED = 401;

/**
 * Para las peticiones a la API: envía la cookie de sesión, agrega la cabecera anti-CSRF y,
 * ante un 401, limpia la sesión y lleva al usuario al login.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith(environment.apiBaseUrl)) {
    return next(request);
  }
  const auth = inject(AuthService);
  const router = inject(Router);
  const secured = request.clone({ withCredentials: true, setHeaders: { [CSRF_HEADER]: CSRF_VALUE } });

  return next(secured).pipe(
    catchError((error: unknown) => {
      const expired =
        error instanceof HttpErrorResponse && error.status === UNAUTHORIZED && !request.url.includes(AUTH_PATH);
      if (expired) {
        auth.markUnauthenticated();
        void router.navigate(['/login']);
      }
      return throwError(() => error);
    }),
  );
};
