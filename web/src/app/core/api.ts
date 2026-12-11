import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Advisory, ComponentView, Ecosystem, ExposureStatus, ExposureView, Overview, Page, ServiceSummary, Severity,
  SnapshotResult, SnapshotView, Tier,
} from './models';

type Query = Record<string, string | number | null | undefined>;

/** Every call the console makes. Paths and parameters are built here, nowhere else. */
@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  overview(): Observable<Overview> {
    return this.http.get<Overview>('/api/overview');
  }

  services(): Observable<ServiceSummary[]> {
    return this.http.get<ServiceSummary[]>('/api/services');
  }

  service(id: string): Observable<ServiceSummary> {
    return this.http.get<ServiceSummary>(`/api/services/${encodeURIComponent(id)}`);
  }

  createService(body: { name: string; owner: string; tier: Tier }): Observable<ServiceSummary> {
    return this.http.post<ServiceSummary>('/api/services', body);
  }

  deleteService(id: string): Observable<void> {
    return this.http.delete<void>(`/api/services/${encodeURIComponent(id)}`);
  }

  snapshots(serviceId: string): Observable<SnapshotView[]> {
    return this.http.get<SnapshotView[]>(`/api/services/${encodeURIComponent(serviceId)}/snapshots`);
  }

  upload(serviceId: string, file: File): Observable<SnapshotResult> {
    const body = new FormData();
    body.append('file', file, file.name);
    return this.http.post<SnapshotResult>(`/api/services/${encodeURIComponent(serviceId)}/snapshots`, body);
  }

  components(serviceId: string, q: string, page: number, size = 50): Observable<Page<ComponentView>> {
    return this.http.get<Page<ComponentView>>(`/api/services/${encodeURIComponent(serviceId)}/components`,
      { params: params({ q, page, size }) });
  }

  serviceExposures(serviceId: string, status: ExposureStatus | null, severity: Severity | null, page = 0, size = 50): Observable<Page<ExposureView>> {
    return this.http.get<Page<ExposureView>>(`/api/services/${encodeURIComponent(serviceId)}/exposures`,
      { params: params({ status, severity, page, size }) });
  }

  acknowledge(exposureId: string, by: string, reason: string): Observable<ExposureView> {
    return this.http.post<ExposureView>(`/api/exposures/${encodeURIComponent(exposureId)}/acknowledge`, { by, reason });
  }

  reopen(exposureId: string, by: string): Observable<ExposureView> {
    return this.http.post<ExposureView>(`/api/exposures/${encodeURIComponent(exposureId)}/reopen`, { by });
  }

  blastRadius(advisoryId: string): Observable<ExposureView[]> {
    return this.http.get<ExposureView[]>(`/api/blast-radius/${encodeURIComponent(advisoryId)}`);
  }

  advisories(filter: { ecosystem?: Ecosystem | null; severity?: Severity | null; q?: string; page?: number; size?: number }): Observable<Page<Advisory>> {
    return this.http.get<Page<Advisory>>('/api/advisories', {
      params: params({ ecosystem: filter.ecosystem, severity: filter.severity, q: filter.q, page: filter.page ?? 0, size: filter.size ?? 100 }),
    });
  }

  advisory(id: string): Observable<Advisory> {
    return this.http.get<Advisory>(`/api/advisories/${encodeURIComponent(id)}`);
  }
}

/** Drops empty values so they never reach the query string. */
function params(values: Query): HttpParams {
  let out = new HttpParams();
  for (const [key, value] of Object.entries(values)) {
    if (value === null || value === undefined || value === '') continue;
    out = out.set(key, String(value));
  }
  return out;
}
