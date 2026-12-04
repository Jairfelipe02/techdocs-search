import { HttpErrorResponse } from '@angular/common/http';

import { ProblemDetail } from '../core/models/document.models';

const NETWORK_ERROR = 'No se pudo conectar con el servidor';
const GENERIC_ERROR = 'Ocurrió un error inesperado';

/** Extrae un mensaje legible de una respuesta de error RFC 7807 del backend. */
export function errorMessage(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) {
    return GENERIC_ERROR;
  }
  if (error.status === 0) {
    return NETWORK_ERROR;
  }
  const problem = error.error as ProblemDetail | null;
  if (problem?.errors) {
    return Object.values(problem.errors).join('. ');
  }
  return problem?.detail ?? `${GENERIC_ERROR} (${error.status})`;
}
