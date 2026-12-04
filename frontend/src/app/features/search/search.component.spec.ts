import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject, Subject, of, throwError } from 'rxjs';

import { DocumentStatusEvent, DocumentSummary, SearchResponse } from '../../core/models/document.models';
import { DocumentsApiService } from '../../core/services/documents-api.service';
import { RealtimeService } from '../../core/services/realtime.service';
import { SearchComponent } from './search.component';

describe('SearchComponent', () => {
  const summary: DocumentSummary = {
    id: '1',
    title: 'Guía de Kafka',
    author: 'Ana',
    category: 'Arq',
    tags: ['mensajeria'],
    version: '1.0.0',
    fileName: 'kafka.md',
    status: 'INDEXADO',
    errorMessage: null,
    createdAt: '2026-01-01T00:00:00Z',
  };
  const searchResponse: SearchResponse = {
    tookMs: 12,
    results: {
      content: [{ document: summary, titleHighlight: 'Guía de <mark>Kafka</mark>', fragments: ['…<mark>kafka</mark>…'] }],
      page: 0,
      size: 10,
      totalElements: 25,
      totalPages: 3,
    },
  };
  const recentPage = { content: [summary], page: 0, size: 10, totalElements: 1, totalPages: 1 };

  let params: BehaviorSubject<ReturnType<typeof convertToParamMap>>;
  let events: Subject<DocumentStatusEvent>;
  let api: { search: jasmine.Spy; list: jasmine.Spy };
  let router: { navigate: jasmine.Spy };

  const create = () => {
    const fixture = TestBed.createComponent(SearchComponent);
    fixture.detectChanges();
    return fixture;
  };
  const text = (fixture: ReturnType<typeof create>) => (fixture.nativeElement as HTMLElement).textContent ?? '';

  beforeEach(() => {
    params = new BehaviorSubject(convertToParamMap({}));
    events = new Subject<DocumentStatusEvent>();
    api = {
      search: jasmine.createSpy('search').and.returnValue(of(searchResponse)),
      list: jasmine.createSpy('list').and.returnValue(of(recentPage)),
    };
    TestBed.configureTestingModule({
      imports: [SearchComponent],
      providers: [
        provideRouter([]),
        { provide: DocumentsApiService, useValue: api },
        { provide: RealtimeService, useValue: { events$: events.asObservable() } },
        { provide: ActivatedRoute, useValue: { queryParamMap: params, snapshot: { get queryParamMap() { return params.value; } } } },
      ],
    });
    router = { navigate: spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true) };
  });

  it('muestra documentos recientes cuando no hay consulta', () => {
    const fixture = create();

    expect(api.list).toHaveBeenCalledWith(0, 10);
    expect(api.search).not.toHaveBeenCalled();
    expect(text(fixture)).toContain('Documentos recientes');
    expect(text(fixture)).toContain('Guía de Kafka');
  });

  it('busca con los parámetros de la URL y muestra total, tiempo y resaltado', () => {
    params.next(convertToParamMap({ q: 'kafka', page: '1' }));

    const fixture = create();

    expect(api.search).toHaveBeenCalledWith('kafka', 1, 10);
    expect(text(fixture)).toContain('25 resultado(s)');
    expect(text(fixture)).toContain('12 ms');
    expect((fixture.nativeElement as HTMLElement).querySelector('mark')?.textContent).toBe('Kafka');
  });

  it('navega con la consulta al enviar el formulario', () => {
    const fixture = create();
    fixture.componentInstance['queryControl'].setValue('  event sourcing ');

    fixture.componentInstance['search']();

    expect(router.navigate).toHaveBeenCalledWith([], { queryParams: { q: 'event sourcing', page: null } });
  });

  it('pagina conservando la consulta', () => {
    params.next(convertToParamMap({ q: 'kafka' }));
    const fixture = create();

    fixture.componentInstance['goToPage'](2);

    expect(router.navigate).toHaveBeenCalledWith([], { queryParams: { page: 2 }, queryParamsHandling: 'merge' });
    expect(fixture.componentInstance['totalPages']()).toBe(3);
    expect(fixture.componentInstance['currentPage']()).toBe(0);
  });

  it('muestra el mensaje del backend cuando la búsqueda falla', () => {
    params.next(convertToParamMap({ q: 'x' }));
    api.search.and.returnValue(throwError(() => new HttpErrorResponse({ status: 400, error: { detail: 'Consulta inválida' } })));

    const fixture = create();

    expect(text(fixture)).toContain('Consulta inválida');
  });

  it('refresca el listado reciente cuando llega un evento en tiempo real', () => {
    create();
    api.list.calls.reset();

    events.next({ documentId: '1', status: 'INDEXADO', errorMessage: null });

    expect(api.list).toHaveBeenCalledTimes(1);
  });

  it('no refresca el listado por eventos mientras hay una búsqueda activa', () => {
    params.next(convertToParamMap({ q: 'kafka' }));
    create();
    api.search.calls.reset();

    events.next({ documentId: '1', status: 'INDEXADO', errorMessage: null });

    expect(api.search).not.toHaveBeenCalled();
  });
});
