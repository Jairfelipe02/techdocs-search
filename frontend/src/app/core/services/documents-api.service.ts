import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  DocumentDetail,
  DocumentSummary,
  PageResponse,
  SearchResponse,
  UploadMetadata,
  UploadResponse,
} from '../models/document.models';

/** Cliente HTTP de la API de documentos. */
@Injectable({ providedIn: 'root' })
export class DocumentsApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/documents`;

  /** Sube un archivo con sus metadatos (multipart). Responde 202 con estado PROCESANDO. */
  upload(file: File, metadata: UploadMetadata): Observable<UploadResponse> {
    const form = new FormData();
    form.append('file', file, file.name);
    form.append('metadata', new Blob([JSON.stringify(metadata)], { type: 'application/json' }));
    return this.http.post<UploadResponse>(this.baseUrl, form);
  }

  search(query: string, page: number, size: number): Observable<SearchResponse> {
    const params = new HttpParams().set('q', query).set('page', page).set('size', size);
    return this.http.get<SearchResponse>(`${this.baseUrl}/search`, { params });
  }

  list(page: number, size: number): Observable<PageResponse<DocumentSummary>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<PageResponse<DocumentSummary>>(this.baseUrl, { params });
  }

  get(id: string): Observable<DocumentDetail> {
    return this.http.get<DocumentDetail>(`${this.baseUrl}/${encodeURIComponent(id)}`);
  }
}
