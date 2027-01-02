/** 1250 is «12,50 €». */
export function euros(cents: number): string {
  return `${Math.floor(cents / 100)},${String(cents % 100).padEnd(2, '0')} €`;
}
