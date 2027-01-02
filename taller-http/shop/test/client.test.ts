import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import type { AddressInfo } from 'node:net';
import { test } from 'node:test';
import { PickupsClient } from '../src/client.ts';

/** A server that answers always the same and keeps what it received. */
async function withServer(status: number, body: unknown, use: (client: PickupsClient, paths: string[]) => Promise<void>) {
  const paths: string[] = [];
  const server = createServer((request, response) => {
    paths.push(`${request.method} ${request.url}`);
    response.writeHead(status, { 'content-type': 'application/json' }).end(JSON.stringify(body));
  });
  await new Promise<void>((done) => server.listen(0, done));
  try {
    await use(new PickupsClient(`http://localhost:${(server.address() as AddressInfo).port}`), paths);
  } finally {
    server.close();
  }
}

test('finds a pickup', async () => {
  await withServer(200, { reference: 'FLOR-101' }, async (client, paths) => {
    assert.equal((await client.find('FLOR-101')).reference, 'FLOR-101');
    assert.deepEqual(paths, ['GET /pickups/FLOR-101']);
  });
});

test('says the status when it goes wrong', async () => {
  await withServer(404, {}, async (client) => {
    await assert.rejects(client.find('NO'), /404/);
  });
});
