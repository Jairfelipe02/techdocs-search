import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { EMPTY, catchError, finalize, from, map, mergeMap } from 'rxjs';

import { UploadMetadata } from '../../core/models/document.models';
import { DocumentsApiService } from '../../core/services/documents-api.service';
import { ToastService } from '../../core/services/toast.service';
import { UploadTrackerService } from '../../core/services/upload-tracker.service';
import { errorMessage } from '../../shared/http-error';
import { StatusBadgeComponent } from '../../shared/status-badge/status-badge.component';

const MAX_FILE_BYTES = 10 * 1024 * 1024;
const MAX_PARALLEL_UPLOADS = 3;
const ALLOWED_EXTENSIONS = ['txt', 'md', 'pdf'];
const MAX_TAGS = 10;

interface PendingFile {
  file: File;
  title: string;
}

@Component({
  selector: 'app-upload',
  imports: [ReactiveFormsModule, RouterLink, StatusBadgeComponent],
  templateUrl: './upload.component.html',
  styleUrl: './upload.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UploadComponent {
  private readonly api = inject(DocumentsApiService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly tracker = inject(UploadTrackerService);

  protected readonly form = new FormGroup({
    author: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(100)] }),
    category: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(100)] }),
    tags: new FormControl('', { nonNullable: true }),
    version: new FormControl('1.0.0', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(20), Validators.pattern(/^[\w.\-+]+$/)],
    }),
  });

  protected readonly items = signal<PendingFile[]>([]);
  protected readonly submitting = signal(false);
  protected readonly canSubmit = computed(
    () => this.items().length > 0 && this.items().every((item) => item.title.trim().length > 0),
  );
  protected readonly allowedLabel = ALLOWED_EXTENSIONS.map((ext) => `.${ext}`).join(', ');

  protected onFilesSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const files = Array.from(input.files ?? []);
    const accepted = files.filter((file) => this.isAcceptable(file));
    this.items.update((list) => [...list, ...accepted.map((file) => ({ file, title: this.titleFrom(file.name) }))]);
    input.value = '';
  }

  protected updateTitle(index: number, event: Event): void {
    const title = (event.target as HTMLInputElement).value;
    this.items.update((list) => list.map((item, i) => (i === index ? { ...item, title } : item)));
  }

  protected removeItem(index: number): void {
    this.items.update((list) => list.filter((_, i) => i !== index));
  }

  protected submit(): void {
    if (this.form.invalid || !this.canSubmit()) {
      this.form.markAllAsTouched();
      return;
    }
    const shared = this.form.getRawValue();
    this.submitting.set(true);
    from(this.items())
      .pipe(
        mergeMap(
          (item) =>
            this.api.upload(item.file, this.toMetadata(item.title, shared)).pipe(
              map((response) => ({ item, response })),
              catchError((error: unknown) => {
                this.toast.show('error', `${item.file.name}: ${errorMessage(error)}`);
                return EMPTY;
              }),
            ),
          MAX_PARALLEL_UPLOADS,
        ),
        finalize(() => this.submitting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(({ item, response }) => {
        this.tracker.track(response.id, item.title);
        this.items.update((list) => list.filter((pending) => pending !== item));
      });
  }

  private toMetadata(title: string, shared: { author: string; category: string; tags: string; version: string }): UploadMetadata {
    const tags = shared.tags
      .split(',')
      .map((tag) => tag.trim())
      .filter((tag) => tag.length > 0)
      .slice(0, MAX_TAGS);
    return { title: title.trim(), author: shared.author.trim(), category: shared.category.trim(), tags, version: shared.version.trim() };
  }

  private isAcceptable(file: File): boolean {
    const extension = file.name.split('.').pop()?.toLowerCase() ?? '';
    if (!ALLOWED_EXTENSIONS.includes(extension)) {
      this.toast.show('error', `${file.name}: formato no soportado (use ${this.allowedLabel})`);
      return false;
    }
    if (file.size > MAX_FILE_BYTES) {
      this.toast.show('error', `${file.name}: supera el máximo de 10 MB`);
      return false;
    }
    return true;
  }

  private titleFrom(fileName: string): string {
    return fileName.replace(/\.[^.]+$/, '').replace(/[_-]+/g, ' ').trim();
  }
}
