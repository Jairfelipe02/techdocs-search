import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, ParamMap, Router, RouterLink } from '@angular/router';
import { EMPTY, Observable, Subject, catchError, filter, finalize, map, merge, switchMap, tap } from 'rxjs';

import { DocumentSummary, PageResponse, SearchResponse } from '../../core/models/document.models';
import { DocumentsApiService } from '../../core/services/documents-api.service';
import { RealtimeService } from '../../core/services/realtime.service';
import { errorMessage } from '../../shared/http-error';
import { StatusBadgeComponent } from '../../shared/status-badge/status-badge.component';

const PAGE_SIZE = 10;

@Component({
  selector: 'app-search',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, StatusBadgeComponent],
  templateUrl: './search.component.html',
  styleUrl: './search.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SearchComponent implements OnInit {
  private readonly api = inject(DocumentsApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly realtime = inject(RealtimeService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly reload$ = new Subject<void>();

  protected readonly queryControl = new FormControl('', { nonNullable: true });
  protected readonly query = signal('');
  protected readonly results = signal<SearchResponse | null>(null);
  protected readonly recent = signal<PageResponse<DocumentSummary> | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const params$ = merge(this.route.queryParamMap, this.reload$.pipe(map(() => this.route.snapshot.queryParamMap)));
    params$
      .pipe(
        switchMap((params) => this.load(params)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe();

    // Cuando un documento termina de procesarse se refresca el listado visible (sin polling).
    this.realtime.events$
      .pipe(
        filter(() => this.query() === ''),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(() => this.reload$.next());
  }

  protected search(): void {
    const q = this.queryControl.value.trim();
    void this.router.navigate([], { queryParams: { q: q || null, page: null } });
  }

  protected goToPage(page: number): void {
    void this.router.navigate([], { queryParams: { page }, queryParamsHandling: 'merge' });
  }

  protected currentPage(): number {
    return this.results()?.results.page ?? this.recent()?.page ?? 0;
  }

  protected totalPages(): number {
    return this.results()?.results.totalPages ?? this.recent()?.totalPages ?? 0;
  }

  private load(params: ParamMap): Observable<unknown> {
    const q = params.get('q')?.trim() ?? '';
    const page = Math.max(0, Number(params.get('page') ?? 0) || 0);
    this.query.set(q);
    this.queryControl.setValue(q, { emitEvent: false });
    this.loading.set(true);
    this.error.set(null);

    const request$: Observable<unknown> = q
      ? this.api.search(q, page, PAGE_SIZE).pipe(
          tap((response) => {
            this.results.set(response);
            this.recent.set(null);
          }),
        )
      : this.api.list(page, PAGE_SIZE).pipe(
          tap((response) => {
            this.recent.set(response);
            this.results.set(null);
          }),
        );

    return request$.pipe(
      catchError((err: unknown) => {
        this.error.set(errorMessage(err));
        return EMPTY;
      }),
      finalize(() => this.loading.set(false)),
    );
  }
}
