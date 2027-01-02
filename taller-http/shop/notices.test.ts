// The notices that are solved in the shop. Called from the grader against the learner's src/client.ts.
import assert from 'node:assert/strict';
import { createServer, type IncomingMessage } from 'node:http';
import type { AddressInfo } from 'node:net';
import { test } from 'node:test';
import { PickupsClient } from '../src/client.ts';

const PICKUP = { reference: 'A-1', shop: 's', address: 'a', grams: 1, collectAt: '2026-05-04T10:00:00+02:00' };

async function requestOf(use: (client: PickupsClient) => Promise<unknown>): Promise<IncomingMessage> {
  let received: IncomingMessage | undefined;
  const server = createServer((request, response) => {
    received = request;
    request.resume();
    response.writeHead(200, { 'content-type': 'application/json' }).end('{"reference":"x"}');
  });
  await new Promise<void>((done) => server.listen(0, done));
  try {
    await use(new PickupsClient(`http://localhost:${(server.address() as AddressInfo).port}`));
  } finally {
    server.close();
  }
  return received!;
}

test('registering says that the body is JSON', async () => {
  const request = await requestOf((client) => client.register(PICKUP as never));
  assert.match(request.headers['content-type'] ?? '(sin Content-Type)', /^application\/json/);
});

for (const reference of ['LIBRO-8#B', 'A?B', 'A 100%']) {
  test(`asks for the reference ${reference}`, async () => {
    const request = await requestOf((client) => client.find(reference));
    assert.equal(request.url, `/pickups/${encodeURIComponent(reference)}`);
  });
  test(`cancels the reference ${reference}`, async () => {
    const request = await requestOf((client) => client.cancel(reference));
    assert.equal(request.url, `/pickups/${encodeURIComponent(reference)}/cancel`);
  });
}
