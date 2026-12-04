import { Injectable, InjectionToken, NgZone, inject, signal } from '@angular/core';
import { Observable, Subject } from 'rxjs';

import { environment } from '../../../environments/environment';
import { DocumentStatusEvent } from '../models/document.models';
import { AuthService } from './auth.service';

export type EventSourceFactory = (url: string) => EventSource;

export const EVENT_SOURCE_FACTORY = new InjectionToken<EventSourceFactory>('EVENT_SOURCE_FACTORY', {
  providedIn: 'root',
  factory: () => (url: string) => new EventSource(url, { withCredentials: true }),
});

const STATUS_EVENT = 'document-status';

/**
 * Conexión SSE con el backend. Emite un evento cada vez que un documento cambia de estado.
 * EventSource reconecta automáticamente si la conexión se cae.
 */
@Injectable({ providedIn: 'root' })
export class RealtimeService {
  private readonly zone = inject(NgZone);
  private readonly auth = inject(AuthService);
  private readonly createSource = inject(EVENT_SOURCE_FACTORY);
  private readonly subject = new Subject<DocumentStatusEvent>();
  private source: EventSource | null = null;

  readonly events$: Observable<DocumentStatusEvent> = this.subject.asObservable();
  readonly connected = signal(false);

  connect(): void {
    if (this.source && this.source.readyState !== EventSource.CLOSED) {
      return;
    }
    const source = this.createSource(`${environment.apiBaseUrl}/events`);
    source.onopen = () => this.zone.run(() => this.connected.set(true));
    source.onerror = () => this.zone.run(() => this.onConnectionError(source));
    source.addEventListener(STATUS_EVENT, (event: Event) => this.handle(event as MessageEvent<string>));
    this.source = source;
  }

  disconnect(): void {
    this.source?.close();
    this.source = null;
    this.connected.set(false);
  }

  /**
   * EventSource reconecta solo, salvo que el servidor responda con error (por ejemplo, 401 por
   * sesión vencida): en ese caso se cierra y se verifica la sesión para llevar al usuario al login.
   */
  private onConnectionError(source: EventSource): void {
    this.connected.set(false);
    if (source.readyState === EventSource.CLOSED) {
      this.auth.checkSession().subscribe();
    }
  }

  private handle(event: MessageEvent<string>): void {
    try {
      const payload = JSON.parse(event.data) as DocumentStatusEvent;
      this.zone.run(() => this.subject.next(payload));
    } catch {
      // Evento con formato inesperado: se ignora sin afectar la conexión.
    }
  }
}
