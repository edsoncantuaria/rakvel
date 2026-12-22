import { Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';

export interface ApiError {
  timestamp: string;
  status: number;
  code: string;
  message: string;
  fieldErrors?: Record<string, string>;
}

export class ApiFailure {
  constructor(public error: ApiError) {}
  get message(): string {
    return this.error?.message || 'Unexpected error';
  }
  get code(): string {
    return this.error?.code || '';
  }
}

@Injectable({ providedIn: 'root' })
export class ApiService {

  readonly base = '/api/v1';

  constructor(private http: HttpClient) {}

  get<T>(path: string, params?: Record<string, string | number | undefined | null>): Observable<T> {
    return this.http.get<T>(this.base + path, { params: this.clean(params) })
      .pipe(catchError(e => this.wrap(e)));
  }

  post<T>(path: string, body?: unknown): Observable<T> {
    return this.http.post<T>(this.base + path, body ?? {}).pipe(catchError(e => this.wrap(e)));
  }

  patch<T>(path: string, body: unknown): Observable<T> {
    return this.http.patch<T>(this.base + path, body).pipe(catchError(e => this.wrap(e)));
  }

  put<T>(path: string, body: unknown): Observable<T> {
    return this.http.put<T>(this.base + path, body).pipe(catchError(e => this.wrap(e)));
  }

  delete<T>(path: string): Observable<T> {
    return this.http.delete<T>(this.base + path).pipe(catchError(e => this.wrap(e)));
  }

  private clean(params?: Record<string, string | number | undefined | null>) {
    if (!params) return undefined;
    const out: Record<string, string> = {};
    for (const [k, v] of Object.entries(params)) {
      if (v !== undefined && v !== null && v !== '') out[k] = String(v);
    }
    return out;
  }

  private wrap(e: { status?: number; error?: ApiError }): Observable<never> {
    const failure = new ApiFailure(e.error ?? {
      timestamp: new Date().toISOString(),
      status: e.status ?? 0,
      code: 'network_error',
      message: 'Could not reach the server. Check the connection and try again.',
    });
    return throwError(() => failure);
  }
}

/** Paged list shape returned by the backend where relevant. */
export interface Page<T> {
  content: T[];
  page: number;
  totalElements: number;
  totalPages: number;
}
