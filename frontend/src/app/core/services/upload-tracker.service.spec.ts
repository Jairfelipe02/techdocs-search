import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';

import { DocumentDetail, DocumentStatusEvent } from '../models/document.models';
import { DocumentsApiService } from './documents-api.service';
import { RealtimeService } from './realtime.service';
import { ToastService } from './toast.service';
import { UploadTrackerService } from './upload-tracker.service';

describe('UploadTrackerService', () => {
  let events: Subject<DocumentStatusEvent>;
  let api: { get: jasmine.Spy };
  let toast: ToastService;
  let tracker: UploadTrackerService;

  const detail = (status: DocumentDetail['status'], errorMessage: string | null = null): DocumentDetail =>
    ({ id: '1', status, errorMessage }) as DocumentDetail;

  beforeEach(() => {
    events = new Subject<DocumentStatusEvent>();
    api = { get: jasmine.createSpy('get').and.returnValue(of(detail('PROCESANDO'))) };
    TestBed.configureTestingModule({
      providers: [
        { provide: DocumentsApiService, useValue: api },
        { provide: RealtimeService, useValue: { events$: events.asObservable() } },
      ],
    });
    toast = TestBed.inject(ToastService);
    tracker = TestBed.inject(UploadTrackerService);
  });

  it('registra la carga en PROCESANDO', () => {
    tracker.track('1', 'Guía');

    expect(tracker.uploads()).toEqual([{ id: '1', title: 'Guía', status: 'PROCESANDO', errorMessage: null }]);
  });

  it('pasa a INDEXADO al recibir el evento y notifica', () => {
    tracker.track('1', 'Guía');

    events.next({ documentId: '1', status: 'INDEXADO', errorMessage: null });

    expect(tracker.uploads()[0].status).toBe('INDEXADO');
    expect(toast.toasts()[0].kind).toBe('success');
  });

  it('pasa a ERROR con el motivo y notifica el fallo', () => {
    tracker.track('1', 'Guía');

    events.next({ documentId: '1', status: 'ERROR', errorMessage: 'PDF corrupto' });

    expect(tracker.uploads()[0].errorMessage).toBe('PDF corrupto');
    expect(toast.toasts()[0].kind).toBe('error');
    expect(toast.toasts()[0].message).toContain('PDF corrupto');
  });

  it('ignora eventos de documentos no seguidos', () => {
    tracker.track('1', 'Guía');

    events.next({ documentId: '999', status: 'INDEXADO', errorMessage: null });

    expect(tracker.uploads()[0].status).toBe('PROCESANDO');
    expect(toast.toasts()).toEqual([]);
  });

  it('reconcilia sin notificar si el evento llegó antes que la respuesta HTTP', () => {
    api.get.and.returnValue(of(detail('INDEXADO')));

    tracker.track('1', 'Guía');

    expect(tracker.uploads()[0].status).toBe('INDEXADO');
    expect(toast.toasts()).toEqual([]);
  });

  it('tolera un fallo al consultar el estado', () => {
    api.get.and.returnValue(throwError(() => new Error('fail')));

    tracker.track('1', 'Guía');

    expect(tracker.uploads()[0].status).toBe('PROCESANDO');
  });

  it('limpia los finalizados y conserva los pendientes', () => {
    tracker.track('1', 'A');
    tracker.track('2', 'B');
    events.next({ documentId: '1', status: 'INDEXADO', errorMessage: null });

    tracker.clearFinished();

    expect(tracker.uploads().map((u) => u.id)).toEqual(['2']);
  });
});
