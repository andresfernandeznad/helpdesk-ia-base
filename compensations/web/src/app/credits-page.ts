import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import type { Credit, MonthOfCredits } from './credit';
import { euros } from './euros';
import { TODAY, previousMonth } from './today';

@Component({
  selector: 'app-credits-page',
  template: `
    <h1>Abonos</h1>
    <label for="month">Mes</label>
    <input id="month" type="month" [value]="month()" (change)="month.set($any($event.target).value)" />

    @if (credits.isLoading()) {
      <p role="status">Cargando…</p>
    } @else if (credits.error()) {
      <p role="alert">No se han podido cargar los abonos.</p>
      <button type="button" (click)="credits.reload()">Reintentar</button>
    } @else {
      <ul>
        @for (credit of items(); track credit.id) {
          <li>
            <span>{{ credit.customer }}</span>
            <strong>{{ euros(credit.amountCents) }}</strong>
            @if (credit.status === 'APPROVED') {
              <span>Aprobado</span>
            } @else {
              <button type="button" [disabled]="approving() !== null" [attr.aria-label]="'Aprobar el abono de ' + credit.customer" (click)="approve(credit)">
                Aprobar
              </button>
            }
          </li>
        } @empty {
          <li>Nadie tiene abonos este mes</li>
        }
      </ul>
      <p>Por aprobar: {{ euros(pendingCents()) }}</p>
      @if (problem()) { <p role="alert">{{ problem() }}</p> }
    }
  `,
})
export class CreditsPage {
  private readonly http = inject(HttpClient);
  protected readonly euros = euros;
  protected readonly month = signal(previousMonth(inject(TODAY)()));
  protected readonly credits = httpResource<MonthOfCredits>(() => ({ url: '/api/credits', params: { month: this.month() } }));
  protected readonly items = computed(() => (this.credits.hasValue() ? this.credits.value().items : []));
  protected readonly pendingCents = computed(() =>
    this.items().filter((credit) => credit.status === 'PENDING').reduce((sum, credit) => sum + credit.amountCents, 0));
  /** The one being approved, if any. */
  protected readonly approving = signal<number | null>(null);
  protected readonly problem = signal('');

  protected async approve(credit: Credit): Promise<void> {
    if (this.approving() !== null) return;
    this.approving.set(credit.id);
    this.problem.set('');
    try {
      const approved = await firstValueFrom(this.http.post<Credit>(`/api/credits/${credit.id}/approval`, null));
      this.credits.update((month) => month && { ...month, items: month.items.map((each) => (each.id === approved.id ? approved : each)) });
    } catch {
      this.problem.set(`No se ha podido aprobar el abono de ${credit.customer}. Sigue pendiente.`);
    } finally {
      this.approving.set(null);
    }
  }
}
