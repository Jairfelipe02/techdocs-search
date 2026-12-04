import { HttpErrorResponse } from '@angular/common/http';

import { errorMessage } from './http-error';

describe('errorMessage', () => {
  it('usa el detalle del backend', () => {
    const error = new HttpErrorResponse({ status: 400, error: { detail: 'Archivo vacío' } });

    expect(errorMessage(error)).toBe('Archivo vacío');
  });

  it('une los errores de validación por campo', () => {
    const error = new HttpErrorResponse({ status: 400, error: { errors: { title: 'obligatorio', version: 'inválida' } } });

    expect(errorMessage(error)).toBe('obligatorio. inválida');
  });

  it('informa cuando no hay conexión con el servidor', () => {
    expect(errorMessage(new HttpErrorResponse({ status: 0 }))).toBe('No se pudo conectar con el servidor');
  });

  it('incluye el código cuando no hay detalle', () => {
    expect(errorMessage(new HttpErrorResponse({ status: 500 }))).toContain('(500)');
  });

  it('devuelve un mensaje genérico para errores desconocidos', () => {
    expect(errorMessage(new Error('x'))).toBe('Ocurrió un error inesperado');
  });
});
