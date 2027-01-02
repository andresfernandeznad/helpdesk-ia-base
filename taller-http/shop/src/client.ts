/** What the shop's web page uses to talk to the pickups API. */

export interface Pickup {
  reference: string;
  shop: string;
  address: string;
  grams: number;
  collectAt: string;
  notes: string;
  status: string;
}

export interface NewPickup {
  reference: string;
  shop: string;
  address: string;
  grams: number;
  collectAt: string;
  notes?: string;
}

export class PickupsClient {
  private readonly url: string;

  constructor(url = 'http://localhost:8080') {
    this.url = url;
  }

  async register(pickup: NewPickup): Promise<Pickup> {
    const response = await fetch(`${this.url}/pickups`, {
      method: 'POST',
      body: JSON.stringify(pickup),
    });
    return this.read(response);
  }

  async find(reference: string): Promise<Pickup> {
    const response = await fetch(`${this.url}/pickups/${reference}`);
    return this.read(response);
  }

  async cancel(reference: string): Promise<Pickup> {
    const response = await fetch(`${this.url}/pickups/${reference}/cancel`, { method: 'POST' });
    return this.read(response);
  }

  private async read(response: Response): Promise<Pickup> {
    if (!response.ok) {
      throw new Error(`La API ha respondido ${response.status}`);
    }
    return (await response.json()) as Pickup;
  }
}
