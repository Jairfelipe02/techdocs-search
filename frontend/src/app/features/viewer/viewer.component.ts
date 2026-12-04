import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { EMPTY, Observable, catchError, filter, finalize, map, merge, switchMap, tap } from 'rxjs';

import { DocumentDetail } from '../../core/models/document.models';
import { DocumentsApiService } from '../../core/services/documents-api.service';
import { RealtimeService } from '../../core/services/realtime.service';
import { parseBlocks } from '../../shared/content-blocks';
import { errorMessage } from '../../shared/http-error';
import { StatusBadgeComponent } from '../../shared/status-badge/status-badge.component';

const BYTES_PER_KB = 1024;

@Component({
  selector: 'app-viewer',
  imports: [RouterLink, DatePipe, StatusBadgeComponent],
  templateUrl: './viewer.component.html',
  styleUrl: './viewer.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ViewerComponent implements OnInit {
  private readonly api = inject(DocumentsApiService);
  private readonly realtime = inject(RealtimeService);
  private readonly destroyRef = inject(DestroyRef);

  /** Identificador de la ruta `/documents/:id` (component input binding). */
  readonly id = input.required<string>();

  protected readonly document = signal<DocumentDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly blocks = computed(() => {
    const doc = this.document();
    return doc?.content ? parseBlocks(doc.content, doc.fileType === 'MD') : [];
  });

  protected readonly sizeLabel = computed(() => {
    const bytes = this.document()?.sizeBytes ?? 0;
    return bytes < BYTES_PER_KB * BYTES_PER_KB
      ? `${(bytes / BYTES_PER_KB).toFixed(1)} KB`
      : `${(bytes / (BYTES_PER_KB * BYTES_PER_KB)).toFixed(1)} MB`;
  });

  private readonly id$ = toObservable(this.id);

  ngOnInit(): void {
    // Si el documento aún se procesa, el evento SSE recarga la vista sin refrescar manualmente.
    const statusChanges$ = this.realtime.events$.pipe(
      filter((event) => event.documentId === this.id()),
      map((event) => event.documentId),
    );
    merge(this.id$, statusChanges$)
      .pipe(
        switchMap((id) => this.load(id)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe();
  }

  private load(id: string): Observable<unknown> {
    this.error.set(null);
    return this.api.get(id).pipe(
      tap((doc) => this.document.set(doc)),
      catchError((err: unknown) => {
        this.document.set(null);
        this.error.set(errorMessage(err));
        return EMPTY;
      }),
      finalize(() => this.loading.set(false)),
    );
  }
}
