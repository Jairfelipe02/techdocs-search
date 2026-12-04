import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';

import { AuthService } from '../services/auth.service';

/** Solo deja entrar a rutas protegidas con una sesión válida; si no, redirige al login. */
export const authGuard: CanActivateFn = () => {
  const router = inject(Router);
  return inject(AuthService)
    .ensureSession()
    .pipe(map((valid) => (valid ? true : router.createUrlTree(['/login']))));
};
