/** Shapes the two services return. They mirror the Java records; nothing here is trusted for anything but display. */

export type Severity = 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';
export type ExposureStatus = 'OPEN' | 'ACKNOWLEDGED' | 'RESOLVED';
export type Ecosystem = 'NPM' | 'MAVEN' | 'PYPI';
export type Tier = 'CRITICAL' | 'STANDARD';

export const SEVERITIES: Severity[] = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'];

export interface Page<T> {
  items: T[];
  total: number;
  page: number;
  size: number;
}

export interface ServiceSummary {
  id: string;
  name: string;
  owner: string;
  tier: Tier;
  createdAt: string;
  componentCount: number;
  openBySeverity: Record<Severity, number>;
  acknowledged: number;
  lastIngestAt: string | null;
}

export interface SnapshotView {
  id: string;
  source: string;
  format: string;
  componentCount: number;
  skipped: number;
  ingestedAt: string;
  active: boolean;
}

export interface SnapshotResult {
  snapshotId: string;
  format: string;
  componentCount: number;
  skipped: number;
  exposuresOpened: number;
  openExposures: number;
}

export interface ComponentView {
  ecosystem: Ecosystem;
  name: string;
  version: string;
  purl: string;
}

export interface ExposureView {
  id: string;
  serviceId: string;
  serviceName: string;
  ecosystem: Ecosystem;
  packageName: string;
  version: string;
  advisoryId: string;
  severity: Severity;
  fixedVersion: string | null;
  summary: string;
  referenceUrl: string;
  status: ExposureStatus;
  detectedAt: string;
  resolvedAt: string | null;
  decidedBy: string | null;
  decisionNote: string | null;
  decidedAt: string | null;
}

export interface TopPackage {
  ecosystem: Ecosystem;
  packageName: string;
  services: number;
  exposures: number;
}

export interface Overview {
  services: number;
  components: number;
  openBySeverity: Record<Severity, number>;
  acknowledged: number;
  servicesAffected: number;
  lastIngestAt: string | null;
  topPackages: TopPackage[];
}

export interface Advisory {
  id: string;
  ecosystem: Ecosystem;
  packageName: string;
  affected: { introduced: string; fixed: string | null }[];
  severity: Severity;
  summary: string;
  referenceUrl: string;
  publishedOn: string | null;
}

/** One line of the live feed, as the inventory service publishes it. */
export interface LiveEvent {
  name: string;
  at: Date;
  data: Record<string, unknown>;
}
