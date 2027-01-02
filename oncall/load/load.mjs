// Repeats what people do on a bad day. Usage: node load/load.mjs <listado|nueve|huecos> [seconds]
const [, , day, seconds = '60'] = process.argv;
const { VISITS = 'http://localhost:8092', TRAVEL = 'http://localhost:8093' } = process.env;
const until = Date.now() + Number(seconds) * 1000;
const pick = (n) => 1 + Math.floor(Math.random() * n);
const pad = (n) => String(n).padStart(2, '0');
const times = new Map();

async function ask(name, path, options) {
  const start = Date.now();
  let status;
  try {
    const answer = await fetch(VISITS + path, options);
    await answer.arrayBuffer();
    status = answer.status;
  } catch (e) {
    status = e.cause?.code ?? e.message;
  }
  const key = `${name} ${status}`;
  times.set(key, [...(times.get(key) ?? []), Date.now() - start]);
}

const actions = {
  list: () => ask('listado del día', `/api/visits?day=2026-11-${pad(1 + pick(28))}`),
  one: () => ask('ver una visita', `/api/visits/${pick(20000)}`),
  slots: () => ask('huecos', `/api/slots?postcode=${28000 + pick(54)}&day=2026-12-${pad(pick(30))}&t=${Date.now()}${pick(1e6)}`),
  book: () => ask('reservar', '/api/visits', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ customerId: pick(5000), technicianId: pick(40), startsAt: new Date(Date.UTC(2027, 0, pick(300), pick(14), pick(4) * 15)), minutes: 30, notes: '' }),
  }),
};

// How many people do each thing at the same time
const days = { listado: { list: 4, one: 2 }, nueve: { book: 20, one: 3 }, huecos: { slots: 12, one: 1 } };
if (!days[day]) {
  console.error('Uso: node load/load.mjs <listado|nueve|huecos> [segundos]');
  process.exit(1);
}

if (day === 'nueve') await fetch(`${TRAVEL}/delay?ms=3000`, { method: 'PUT' });
await Promise.all(Object.entries(days[day]).flatMap(([name, people]) => Array.from({ length: people }, async () => {
  while (Date.now() < until) await actions[name]();
})));
if (day === 'nueve') await fetch(`${TRAVEL}/delay?ms=0`, { method: 'PUT' });

console.log('petición y respuesta | cuántas | mediana | p95 | la peor (ms)');
for (const [name, ms] of [...times].sort()) {
  ms.sort((a, b) => a - b);
  const at = (q) => ms[Math.min(ms.length - 1, Math.floor(ms.length * q))];
  console.log(`${name} | ${ms.length} | ${at(0.5)} | ${at(0.95)} | ${ms.at(-1)}`);
}
