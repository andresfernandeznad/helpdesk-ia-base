// Travel times between postcodes. It belongs to another team: you run it, you do not change it.
// GET /travel?from=28001&to=28030  ->  {"minutes": 17}
// PUT /delay?ms=3000                ->  from now on it takes that long, to rehearse a bad day
// With OTEL_EXPORTER_OTLP_ENDPOINT it sends its traces there.
import { randomBytes } from 'node:crypto';
import { createServer } from 'node:http';

const { PORT = 8093, OTEL_EXPORTER_OTLP_ENDPOINT: collector } = process.env;
let delay = 0;

const server = createServer(async (req, res) => {
  const url = new URL(req.url, 'http://travel');
  const answer = (status, body) => res.writeHead(status, { 'Content-Type': 'application/json' }).end(JSON.stringify(body));
  if (url.pathname === '/health') return answer(200, { status: 'UP' });
  if (url.pathname === '/delay' && req.method === 'PUT') return answer(200, { delay: (delay = Number(url.searchParams.get('ms')) || 0) });
  if (url.pathname !== '/travel') return answer(404, { error: 'not found' });

  const start = Date.now();
  const [from, to] = ['from', 'to'].map((name) => Number(url.searchParams.get(name)));
  if (!from || !to) return answer(400, { error: 'from and to are postcodes' });
  await new Promise((done) => setTimeout(done, delay || 20));
  answer(200, { minutes: 5 + (Math.abs(from - to) % 30) });
  console.log(JSON.stringify({ time: new Date().toISOString(), message: 'travel', from, to, ms: Date.now() - start }));
  span(req.headers.traceparent, start);
});

// One span for each request, in the JSON of OTLP, and hanging from the one of who calls
function span(traceparent, start) {
  if (!collector) return;
  const [, traceId, parentSpanId, flags] = traceparent?.split('-') ?? [, randomBytes(16).toString('hex'), '', '01'];
  if (flags === '00') return;
  const nanos = (ms) => `${ms}000000`;
  const body = {
    resourceSpans: [{
      resource: { attributes: [{ key: 'service.name', value: { stringValue: 'travel' } }] },
      scopeSpans: [{
        spans: [{
          traceId, parentSpanId, spanId: randomBytes(8).toString('hex'),
          name: 'GET /travel', kind: 2, startTimeUnixNano: nanos(start), endTimeUnixNano: nanos(Date.now()),
        }],
      }],
    }],
  };
  fetch(`${collector}/v1/traces`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }).catch(() => {});
}

process.on('SIGTERM', () => server.close(() => process.exit(0)));
server.listen(PORT, () => console.log(JSON.stringify({ time: new Date().toISOString(), message: `listening on ${PORT}` })));
