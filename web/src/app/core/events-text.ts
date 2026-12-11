import { LiveEvent } from './models';

/** Turns a live event into one plain sentence. Unknown events get a neutral line, never raw data. */
export function describeEvent(event: LiveEvent): string {
  const d = event.data;
  const text = (key: string) => (typeof d[key] === 'string' ? (d[key] as string) : '');
  const count = (key: string) => (typeof d[key] === 'number' ? (d[key] as number) : 0);
  switch (event.name) {
    case 'snapshot.ingested':
      return `${text('serviceName')} uploaded ${text('format').toLowerCase().replace(/_/g, ' ')}: ${count('componentCount')} packages, ${count('exposuresOpened')} new exposures.`;
    case 'exposure.opened':
      return `${text('severity').toLowerCase()} ${text('advisoryId')} in ${text('serviceName')}: ${text('packageName')} ${text('version')}.`;
    case 'exposure.updated':
      return `An exposure is now ${text('status').toLowerCase()}.`;
    case 'advisory.changed':
      return `${text('packageName')} advisories changed. ${count('servicesChecked')} services rechecked.`;
    default:
      return 'Update received.';
  }
}

/** Events that change what the overview and service lists show. */
export const REFRESHING_EVENTS = new Set(['snapshot.ingested', 'exposure.opened', 'exposure.updated', 'advisory.changed']);
