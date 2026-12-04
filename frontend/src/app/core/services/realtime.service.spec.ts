import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { DocumentStatusEvent } from '../models/document.models';
import { AuthService } from './auth.service';
import { EVENT_SOURCE_FACTORY, RealtimeService } from './realtime.service';

class FakeEventSource {
  onopen: (() => void) | null = null;
  onerror: (() => void) | null = null;
  readyState = 1;
  closed = false;
  private readonly listeners = new Map<string, (event: Event) => void>();

  constructor(readonly url: string) {}

  addEventListener(type: string, listener: (event: Event) => void): void {
    this.listeners.set(type, listener);
  }

  close(): void {
    this.closed = true;
    this.readyState = 2;
  }

  emit(type: string, data: string): void {
    this.listeners.get(type)?.(new MessageEvent(type, { data }));
  }
}

describe('RealtimeService', () => {
  let source: FakeEventSource;
  let created: number;
  let service: RealtimeService;
  let auth: { checkSession: jasmine.Spy };

  beforeEach(() => {
    created = 0;
    auth = { checkSession: jasmine.createSpy('checkSession').and.returnValue(of(false)) };
    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: auth },
        {
          provide: EVENT_SOURCE_FACTORY,
          useValue: (url: string) => {
            created++;
            source = new FakeEventSource(url);
            return source as unknown as EventSource;
          },
        },
      ],
    });
    service = TestBed.inject(RealtimeService);
  });

  it('se conecta una sola vez al endpoint de eventos', () => {
    service.connect();
    service.connect();

    expect(created).toBe(1);
    expect(source.url).toContain('/events');
  });

  it('refleja el estado de conexión', () => {
    service.connect();

    source.onopen?.();
    expect(service.connected()).toBe(true);
    source.onerror?.();
    expect(service.connected()).toBe(false);
  });

  it('no verifica la sesión cuando EventSource sigue reconectando por sí solo', () => {
    service.connect();

    source.onerror?.();

    expect(auth.checkSession).not.toHaveBeenCalled();
  });

  it('verifica la sesión cuando el servidor cerró la conexión', () => {
    service.connect();
    source.readyState = 2;

    source.onerror?.();

    expect(auth.checkSession).toHaveBeenCalledTimes(1);
  });

  it('crea una conexión nueva si la anterior quedó cerrada', () => {
    service.connect();
    source.readyState = 2;

    service.connect();

    expect(created).toBe(2);
  });

  it('emite los eventos document-status recibidos', () => {
    const received: DocumentStatusEvent[] = [];
    service.events$.subscribe((event) => received.push(event));
    service.connect();

    source.emit('document-status', JSON.stringify({ documentId: '1', status: 'INDEXADO', errorMessage: null }));

    expect(received).toEqual([{ documentId: '1', status: 'INDEXADO', errorMessage: null }]);
  });

  it('ignora eventos con JSON inválido', () => {
    const received: DocumentStatusEvent[] = [];
    service.events$.subscribe((event) => received.push(event));
    service.connect();

    source.emit('document-status', '{no es json');

    expect(received).toEqual([]);
  });

  it('cierra la conexión al desconectar y permite reconectar', () => {
    service.connect();
    const first = source;

    service.disconnect();
    service.connect();

    expect(first.closed).toBe(true);
    expect(created).toBe(2);
  });
});
