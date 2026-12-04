import { Injectable, inject, signal } from '@angular/core';

import { DocumentStatus, DocumentStatusEvent } from '../models/document.models';
import { DocumentsApiService } from './documents-api.service';
import { RealtimeService } from './realtime.service';
import { ToastService } from './toast.service';

export interface TrackedUpload {
  id: string;
  title: string;
  status: DocumentStatus;
  errorMessage: string | null;
}

/**
 * Sigue el estado de los documentos subidos en esta sesión. Se actualiza de forma
 * reactiva con los eventos SSE; no hace polling.
 */
@Injectable({ providedIn: 'root' })
export class UploadTrackerService {
  private readonly api = inject(DocumentsApiService);
  private readonly realtime = inject(RealtimeService);
  private readonly toast = inject(ToastService);

  readonly uploads = signal<TrackedUpload[]>([]);

  constructor() {
    this.realtime.events$.subscribe((event) => this.apply(event));
  }

  /**
   * Registra un documento recién subido. Se consulta su estado una sola vez para cubrir
   * el caso en que el evento SSE llegó antes que la respuesta HTTP de la carga.
   */
  track(id: string, title: string): void {
    this.uploads.update((list) => [{ id, title, status: 'PROCESANDO', errorMessage: null }, ...list]);
    this.api.get(id).subscribe({
      next: (doc) => this.apply({ documentId: id, status: doc.status, errorMessage: doc.errorMessage }, false),
      error: () => undefined,
    });
  }

  clearFinished(): void {
    this.uploads.update((list) => list.filter((item) => item.status === 'PROCESANDO'));
  }

  private apply(event: DocumentStatusEvent, notify = true): void {
    const current = this.uploads().find((item) => item.id === event.documentId);
    if (!current || current.status === event.status) {
      return;
    }
    this.uploads.update((list) =>
      list.map((item) =>
        item.id === event.documentId ? { ...item, status: event.status, errorMessage: event.errorMessage } : item,
      ),
    );
    if (notify) {
      this.notify(current.title, event);
    }
  }

  private notify(title: string, event: DocumentStatusEvent): void {
    if (event.status === 'INDEXADO') {
      this.toast.show('success', `"${title}" ya está indexado y disponible para búsqueda`);
    } else if (event.status === 'ERROR') {
      this.toast.show('error', `"${title}" falló: ${event.errorMessage ?? 'error de procesamiento'}`);
    }
  }
}
