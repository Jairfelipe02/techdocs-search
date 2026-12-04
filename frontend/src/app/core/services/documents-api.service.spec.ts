import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { DocumentsApiService } from './documents-api.service';

describe('DocumentsApiService', () => {
  const base = `${environment.apiBaseUrl}/documents`;
  let service: DocumentsApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(DocumentsApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('envía archivo y metadatos como multipart', () => {
    const file = new File(['hola'], 'guia.md', { type: 'text/markdown' });
    const metadata = { title: 'Guía', author: 'Ana', category: 'Arq', tags: ['api'], version: '1.0.0' };

    service.upload(file, metadata).subscribe((res) => expect(res.status).toBe('PROCESANDO'));

    const req = http.expectOne(base);
    const body = req.request.body as FormData;
    expect(req.request.method).toBe('POST');
    expect((body.get('file') as File).name).toBe('guia.md');
    expect((body.get('metadata') as Blob).type).toBe('application/json');
    req.flush({ id: '1', status: 'PROCESANDO' });
  });

  it('busca con q, page y size', () => {
    service.search('kafka', 2, 10).subscribe();

    const req = http.expectOne((r) => r.url === `${base}/search`);
    expect(req.request.params.get('q')).toBe('kafka');
    expect(req.request.params.get('page')).toBe('2');
    expect(req.request.params.get('size')).toBe('10');
    req.flush({ results: { content: [], page: 2, size: 10, totalElements: 0, totalPages: 0 }, tookMs: 5 });
  });

  it('lista documentos paginados', () => {
    service.list(0, 5).subscribe();

    const req = http.expectOne((r) => r.url === base);
    expect(req.request.params.get('size')).toBe('5');
    req.flush({ content: [], page: 0, size: 5, totalElements: 0, totalPages: 0 });
  });

  it('obtiene el detalle escapando el id', () => {
    service.get('a/b').subscribe();

    http.expectOne(`${base}/a%2Fb`).flush({});
  });
});
