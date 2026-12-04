import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { Subject, of, throwError } from 'rxjs';

import { DocumentDetail, DocumentStatusEvent } from '../../core/models/document.models';
import { DocumentsApiService } from '../../core/services/documents-api.service';
import { RealtimeService } from '../../core/services/realtime.service';
import { ViewerComponent } from './viewer.component';

describe('ViewerComponent', () => {
  const detail = (overrides: Partial<DocumentDetail> = {}): DocumentDetail => ({
    id: '1',
    title: 'Guía de arquitectura',
    author: 'Ana',
    category: 'Arq',
    tags: ['api'],
    version: '2.0.0',
    fileName: 'guia.md',
    fileType: 'MD',
    sizeBytes: 2048,
    status: 'INDEXADO',
    errorMessage: null,
    content: '# Introducción\n\nTexto del documento\n\n- punto uno',
    createdAt: '2026-01-01T00:00:00Z',
    indexedAt: '2026-01-01T00:00:05Z',
    ...overrides,
  });

  let events: Subject<DocumentStatusEvent>;
  let api: { get: jasmine.Spy };

  const create = () => {
    const fixture = TestBed.createComponent(ViewerComponent);
    fixture.componentRef.setInput('id', '1');
    fixture.detectChanges();
    TestBed.flushEffects();
    fixture.detectChanges();
    return fixture;
  };
  const html = (fixture: ReturnType<typeof create>) => fixture.nativeElement as HTMLElement;

  beforeEach(() => {
    events = new Subject<DocumentStatusEvent>();
    api = { get: jasmine.createSpy('get').and.returnValue(of(detail())) };
    TestBed.configureTestingModule({
      imports: [ViewerComponent],
      providers: [
        provideRouter([]),
        { provide: DocumentsApiService, useValue: api },
        { provide: RealtimeService, useValue: { events$: events.asObservable() } },
      ],
    });
  });

  it('muestra metadatos y el cuerpo estructurado del documento', () => {
    const fixture = create();

    expect(api.get).toHaveBeenCalledWith('1');
    expect(html(fixture).querySelector('h1')?.textContent).toContain('Guía de arquitectura');
    expect(html(fixture).textContent).toContain('2.0.0');
    expect(html(fixture).textContent).toContain('2.0 KB');
    expect(html(fixture).querySelector('.b-h1')?.textContent).toBe('Introducción');
    expect(html(fixture).querySelector('.b-li')?.textContent).toContain('punto uno');
  });

  it('indica que el documento se está procesando y se actualiza con el evento', () => {
    api.get.and.returnValue(of(detail({ status: 'PROCESANDO', content: null })));
    const fixture = create();
    expect(html(fixture).textContent).toContain('se está procesando');

    api.get.and.returnValue(of(detail()));
    events.next({ documentId: '1', status: 'INDEXADO', errorMessage: null });
    fixture.detectChanges();

    expect(html(fixture).querySelector('.b-h1')).not.toBeNull();
  });

  it('ignora eventos de otros documentos', () => {
    create();
    api.get.calls.reset();

    events.next({ documentId: '999', status: 'INDEXADO', errorMessage: null });

    expect(api.get).not.toHaveBeenCalled();
  });

  it('muestra el motivo cuando el documento terminó en ERROR', () => {
    api.get.and.returnValue(of(detail({ status: 'ERROR', errorMessage: 'PDF corrupto', content: null })));

    const fixture = create();

    expect(html(fixture).textContent).toContain('PDF corrupto');
  });

  it('muestra un error cuando el documento no existe', () => {
    api.get.and.returnValue(throwError(() => new HttpErrorResponse({ status: 404, error: { detail: 'Documento no encontrado: 1' } })));

    const fixture = create();

    expect(html(fixture).textContent).toContain('Documento no encontrado');
    expect(html(fixture).querySelector('article')).toBeNull();
  });

  it('muestra el tamaño en MB para archivos grandes', () => {
    api.get.and.returnValue(of(detail({ sizeBytes: 3 * 1024 * 1024 })));

    const fixture = create();

    expect(html(fixture).textContent).toContain('3.0 MB');
  });
});
