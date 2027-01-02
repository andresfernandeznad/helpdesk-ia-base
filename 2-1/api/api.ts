/**
 * A stand-in for the HelpDesk IA API of module 1.5, kept in memory. It lets you build the screens
 * without Java or PostgreSQL. It follows the same rules; if the two disagree, the contract wins.
 * It is not a server for real use: the passwords are written here.
 */
import { randomUUID } from 'node:crypto';
import { existsSync, readFileSync, statSync } from 'node:fs';
import { createServer, type IncomingMessage, type ServerResponse } from 'node:http';
import type { AddressInfo } from 'node:net';
import { extname, join, normalize } from 'node:path';

export interface Ticket {
  id: string;
  category: 'OUTAGE' | 'BILLING' | 'QUESTION';
  town: string;
  description: string;
  contactPhone: string | null;
  status: 'OPEN' | 'IN_PROGRESS' | 'CLOSED';
  assignee: string | null;
  createdAt: string;
}

export interface Person {
  name: string;
  email: string;
  role: 'COORDINATOR' | 'TECHNICIAN';
}

/** What the API received, in order. */
export interface Received {
  method: string;
  path: string;
  query: URLSearchParams;
  headers: IncomingMessage['headers'];
  body: any;
}

/** How to answer a request: wait, answer with an error, or cut the connection. */
export interface Trouble {
  when: (request: Received) => boolean;
  times?: number;
  delay?: number;
  status?: number;
  cut?: 'before' | 'after';
}

export const PASSWORD = 'caballo grapa correcto';
const CATEGORIES = ['OUTAGE', 'BILLING', 'QUESTION'];
const STATUSES = ['OPEN', 'IN_PROGRESS', 'CLOSED'];
const TYPES: Record<string, string> = {
  '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.ico': 'image/x-icon',
  '.svg': 'image/svg+xml', '.json': 'application/json', '.woff2': 'font/woff2', '.png': 'image/png',
};

class Problem extends Error {
  status: number;
  errors?: { field: string; message: string }[];
  constructor(status: number, title: string, errors?: { field: string; message: string }[]) {
    super(title);
    this.status = status;
    this.errors = errors;
  }
}

export class FakeApi {
  readonly people = new Map<string, Person & { password: string }>();
  readonly tickets: Ticket[] = [];
  readonly received: Received[] = [];
  readonly troubles: Trouble[] = [];
  readonly sessions = new Map<string, { email?: string; csrf: string }>();
  private readonly versions = new Map<string, number>();
  private readonly keys = new Map<string, { body: string; id: string }>();
  private readonly failures = new Map<string, number>();
  private readonly site?: string;
  private readonly server = createServer((request, response) => void this.handle(request, response));

  /** With `site`, it also serves the built application, as a real server would. */
  constructor(site?: string) {
    this.site = site;
    for (const [name, email, role] of [
      ['Ana', 'ana@example.com', 'COORDINATOR'],
      ['Luis', 'luis@example.com', 'TECHNICIAN'],
      ['Eva', 'eva@example.com', 'TECHNICIAN'],
    ] as const) this.people.set(email, { name, email, role, password: PASSWORD });
  }

  listen(port = 0): Promise<string> {
    return new Promise((resolve) =>
      this.server.listen(port, () => resolve(`http://localhost:${(this.server.address() as AddressInfo).port}`)));
  }

  close(): Promise<void> {
    this.server.closeAllConnections();
    return new Promise((resolve) => this.server.close(() => resolve()));
  }

  add(ticket: Partial<Ticket> = {}): Ticket {
    const minutes = this.tickets.length;
    const whole: Ticket = {
      id: randomUUID(), category: 'OUTAGE', town: 'Villanueva', description: 'Sin fibra desde anoche', contactPhone: '600123123',
      status: 'OPEN', assignee: null, createdAt: new Date(Date.UTC(2027, 0, 4, 8, minutes)).toISOString(), ...ticket,
    };
    this.tickets.push(whole);
    this.versions.set(whole.id, 1);
    return whole;
  }

  /** Somebody else changes the ticket, from another screen. */
  changeElsewhere(id: string, change: Partial<Ticket>): void {
    Object.assign(this.tickets.find((ticket) => ticket.id === id)!, change);
    this.versions.set(id, this.versions.get(id)! + 1);
  }

  /** As if they had expired. */
  endSessions(): void {
    for (const session of this.sessions.values()) session.email = undefined;
  }

  requests(method: string, path: string | RegExp): Received[] {
    return this.received.filter((r) => r.method === method && (typeof path === 'string' ? r.path === path : path.test(r.path)));
  }

  private async handle(request: IncomingMessage, response: ServerResponse): Promise<void> {
    const url = new URL(request.url!, 'http://localhost');
    if (!url.pathname.startsWith('/api/')) return this.file(url.pathname, response);

    const chunks: Buffer[] = [];
    for await (const chunk of request) chunks.push(chunk as Buffer);
    const text = Buffer.concat(chunks).toString();
    let body: any;
    try { body = text ? JSON.parse(text) : undefined; } catch { body = Symbol('unreadable'); }
    const received: Received = { method: request.method!, path: url.pathname.slice(4), query: url.searchParams, headers: request.headers, body };
    this.received.push(received);

    const trouble = this.troubles.find((t) => (t.times ?? 1) > 0 && t.when(received));
    if (trouble) trouble.times = (trouble.times ?? 1) - 1;
    if (trouble?.delay) await new Promise((resolve) => setTimeout(resolve, trouble.delay));
    if (trouble?.cut === 'before') return void request.socket.destroy();

    const cookie = /(?:^|; )SESSION=([^;]+)/.exec(request.headers.cookie ?? '')?.[1];
    let id = cookie && this.sessions.has(cookie) ? cookie : undefined;
    if (!id) {
      id = randomUUID();
      this.sessions.set(id, { csrf: randomUUID() });
    }
    const cookies = (key: string) => response.setHeader('Set-Cookie', [
      `SESSION=${key}; Path=/; HttpOnly; SameSite=Lax`, `XSRF-TOKEN=${this.sessions.get(key)!.csrf}; Path=/; SameSite=Lax`]);
    cookies(id);

    try {
      if (trouble?.status) throw new Problem(trouble.status, 'Ha fallado algo en el servidor');
      if (typeof body === 'symbol') throw new Problem(400, 'No se puede leer la petición');
      const session = this.sessions.get(id)!;
      const open = received.method === 'POST' && received.path === '/tickets';
      if (received.method !== 'GET' && !open && request.headers['x-xsrf-token'] !== session.csrf) throw new Problem(403, 'No tienes permiso');
      const [status, result, headers] = this.route(received, id, cookies);
      if (trouble?.cut === 'after') return void request.socket.destroy();
      for (const [name, value] of Object.entries(headers ?? {})) response.setHeader(name, value);
      response.writeHead(status, result === undefined ? {} : { 'Content-Type': 'application/json' });
      response.end(result === undefined ? undefined : JSON.stringify(result));
    } catch (error) {
      if (!(error instanceof Problem)) console.error(error);
      const problem = error instanceof Problem ? error : new Problem(500, 'Ha fallado algo en el servidor');
      response.writeHead(problem.status, { 'Content-Type': 'application/problem+json' });
      response.end(JSON.stringify({ type: 'about:blank', title: problem.message, status: problem.status, errors: problem.errors }));
    }
  }

  private route(r: Received, sessionId: string, cookies: (key: string) => void): [number, unknown?, Record<string, string>?] {
    const session = this.sessions.get(sessionId)!;
    if (r.path === '/session' && r.method === 'POST') return this.enter(r, sessionId, cookies);
    if (r.path === '/tickets' && r.method === 'POST') return this.register(r);

    const person = session.email ? this.people.get(session.email) : undefined;
    if (!person) throw new Problem(401, 'Hay que entrar');
    const coordinates = person.role === 'COORDINATOR';
    const me = { name: person.name, email: person.email, role: person.role };

    if (r.path === '/session' && r.method === 'GET') return [200, me];
    if (r.path === '/session' && r.method === 'DELETE') {
      this.sessions.delete(sessionId);
      const next = randomUUID();
      this.sessions.set(next, { csrf: randomUUID() });
      cookies(next);
      return [204];
    }
    if (r.path === '/tickets' && r.method === 'GET') {
      const status = r.query.getAll('status');
      if (status.some((value) => !STATUSES.includes(value))) throw new Problem(422, 'Datos no válidos', [{ field: 'status', message: 'Desconocido' }]);
      const town = r.query.get('town');
      const limit = Math.min(Number(r.query.get('limit') ?? 20), 100);
      const from = Number(r.query.get('cursor') ?? 0);
      const all = this.tickets
        .filter((t) => (coordinates || t.assignee === person.email) && (!status.length || status.includes(t.status)) && (town === null || t.town === town))
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
      return [200, { items: all.slice(from, from + limit), nextCursor: all.length > from + limit ? String(from + limit) : null }];
    }
    const one = /^\/tickets\/([^/]+)$/.exec(r.path);
    if (one) {
      const ticket = this.tickets.find((t) => t.id === one[1] && (coordinates || t.assignee === person.email));
      if (!ticket) throw new Problem(404, 'Este aviso no existe');
      if (r.method === 'PATCH') this.change(r, ticket, coordinates);
      if (r.method === 'GET' || r.method === 'PATCH') return [200, ticket, { ETag: `"${this.versions.get(ticket.id)}"` }];
    }
    if (r.path === '/team' && r.method === 'POST') {
      if (!coordinates) throw new Problem(403, 'No tienes permiso');
      return this.join(r.body ?? {});
    }
    throw new Problem(coordinates ? 404 : 403, coordinates ? 'No existe' : 'No tienes permiso');
  }

  private enter(r: Received, old: string, cookies: (key: string) => void): [number, unknown] {
    const email = String(r.body?.email ?? '').trim().toLowerCase();
    const password = String(r.body?.password ?? '');
    const errors = [!email && 'email', !password && 'password'].filter(Boolean).map((field) => ({ field: field as string, message: 'Es obligatorio' }));
    if (errors.length) throw new Problem(422, 'Datos no válidos', errors);
    if ((this.failures.get(email) ?? 0) >= 5) throw new Problem(429, 'Demasiados intentos');
    const person = this.people.get(email);
    if (!person || person.password !== password) {
      this.failures.set(email, (this.failures.get(email) ?? 0) + 1);
      throw new Problem(401, 'Correo o contraseña incorrectos');
    }
    this.failures.delete(email);
    this.sessions.delete(old);
    const id = randomUUID();
    this.sessions.set(id, { email, csrf: randomUUID() });
    cookies(id);
    return [200, { name: person.name, email, role: person.role }];
  }

  private register(r: Received): [number, unknown, Record<string, string>] {
    const key = r.headers['idempotency-key'];
    if (!key) throw new Problem(400, 'Falta Idempotency-Key');
    const body = r.body ?? {};
    const known = this.keys.get(String(key));
    if (known) {
      if (known.body !== JSON.stringify(body)) throw new Problem(422, 'Datos no válidos', [{ field: 'Idempotency-Key', message: 'Ya se ha usado con otro contenido' }]);
      const first = this.tickets.find((t) => t.id === known.id)!;
      return [201, first, { ETag: '"1"', Location: `/tickets/${first.id}` }];
    }
    const errors = [];
    if (!CATEGORIES.includes(body.category)) errors.push({ field: 'category', message: 'Elige avería, factura o consulta' });
    if (!String(body.town ?? '').trim()) errors.push({ field: 'town', message: 'Es obligatorio' });
    if (!String(body.description ?? '').trim()) errors.push({ field: 'description', message: 'Es obligatorio' });
    if (String(body.town ?? '').length > 100) errors.push({ field: 'town', message: 'Como mucho, 100 caracteres' });
    if (String(body.description ?? '').length > 2000) errors.push({ field: 'description', message: 'Como mucho, 2000 caracteres' });
    if (errors.length) throw new Problem(422, 'Datos no válidos', errors);
    const ticket = this.add({ category: body.category, town: body.town, description: body.description, contactPhone: body.contactPhone ?? null });
    this.keys.set(String(key), { body: JSON.stringify(body), id: ticket.id });
    return [201, ticket, { ETag: '"1"', Location: `/tickets/${ticket.id}` }];
  }

  private change(r: Received, ticket: Ticket, coordinates: boolean): void {
    if (!r.headers['content-type']?.startsWith('application/merge-patch+json')) throw new Problem(415, 'Se espera application/merge-patch+json');
    const change = r.body ?? {};
    if (!coordinates && Object.keys(change).some((field) => field !== 'status')) throw new Problem(403, 'No tienes permiso');
    if (!r.headers['if-match']) throw new Problem(428, 'Falta If-Match');
    if (r.headers['if-match'] !== `"${this.versions.get(ticket.id)}"`) throw new Problem(412, 'El aviso ha cambiado');
    const errors = [];
    if ('status' in change && !STATUSES.includes(change.status)) errors.push({ field: 'status', message: 'Desconocido' });
    if (change.assignee && !this.people.has(change.assignee)) errors.push({ field: 'assignee', message: 'No está en el equipo' });
    if (errors.length) throw new Problem(422, 'Datos no válidos', errors);
    this.changeElsewhere(ticket.id, change);
  }

  private join(body: Record<string, string>): [number, unknown] {
    const email = String(body['email'] ?? '').trim().toLowerCase();
    const errors = [];
    if (!String(body['name'] ?? '').trim()) errors.push({ field: 'name', message: 'Es obligatorio' });
    if (!/^[^@\s]+@[^@\s]+$/.test(email)) errors.push({ field: 'email', message: 'No parece un correo' });
    else if (this.people.has(email)) errors.push({ field: 'email', message: 'Ya está en el equipo' });
    if (!['COORDINATOR', 'TECHNICIAN'].includes(body['role'])) errors.push({ field: 'role', message: 'Desconocido' });
    const password = String(body['password'] ?? '');
    if (password.length < 15 || Buffer.byteLength(password) > 72) errors.push({ field: 'password', message: 'Entre 15 caracteres y 72 bytes' });
    if (errors.length) throw new Problem(422, 'Datos no válidos', errors);
    this.people.set(email, { name: body['name'], email, role: body['role'] as Person['role'], password });
    return [201, { name: body['name'], email, role: body['role'] }];
  }

  private file(path: string, response: ServerResponse): void {
    if (!this.site) return void response.writeHead(404).end('La aplicación se abre en http://localhost:4200');
    const wanted = join(this.site, normalize(decodeURIComponent(path)));
    const file = existsSync(wanted) && statSync(wanted).isFile() ? wanted : join(this.site, 'index.html');
    response.writeHead(200, { 'Content-Type': TYPES[extname(file)] ?? 'application/octet-stream' }).end(readFileSync(file));
  }
}
