import { InjectionToken } from '@angular/core';

/** The clock of the application. */
export const TODAY = new InjectionToken<() => Date>('TODAY', { providedIn: 'root', factory: () => () => new Date() });

/** The month before, as «2027-01»: it is the last one that can be settled. */
export function previousMonth(today: Date): string {
  const first = new Date(today.getFullYear(), today.getMonth() - 1, 1);
  return `${first.getFullYear()}-${String(first.getMonth() + 1).padStart(2, '0')}`;
}
