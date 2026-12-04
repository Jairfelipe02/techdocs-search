export type DocumentStatus = 'PROCESANDO' | 'INDEXADO' | 'ERROR';

export interface DocumentSummary {
  id: string;
  title: string;
  author: string;
  category: string;
  tags: string[];
  version: string;
  fileName: string;
  status: DocumentStatus;
  errorMessage: string | null;
  createdAt: string;
}

export interface DocumentDetail extends DocumentSummary {
  fileType: 'TXT' | 'MD' | 'PDF';
  sizeBytes: number;
  content: string | null;
  indexedAt: string | null;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface SearchHit {
  document: DocumentSummary;
  titleHighlight: string;
  fragments: string[];
}

export interface SearchResponse {
  results: PageResponse<SearchHit>;
  tookMs: number;
}

export interface UploadResponse {
  id: string;
  status: DocumentStatus;
}

export interface UploadMetadata {
  title: string;
  author: string;
  category: string;
  tags: string[];
  version: string;
}

export interface DocumentStatusEvent {
  documentId: string;
  status: DocumentStatus;
  errorMessage: string | null;
}

export interface ProblemDetail {
  title?: string;
  detail?: string;
  errors?: Record<string, string>;
}
