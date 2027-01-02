#!/usr/bin/env node
// Read-only MCP server over stdio: one JSON-RPC message per line. No dependencies and no network.
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { createInterface } from 'node:readline';

const dir = resolve(process.env.INCIDENTS_DIR ?? join(import.meta.dirname, 'incidents'));
const VERSIONS = ['2025-11-25', '2025-06-18', '2025-03-26', '2024-11-05'];

const tools = [
  {
    name: 'list_incidents',
    description: 'Lista las incidencias de soporte: identificador y título.',
    inputSchema: { type: 'object', properties: {} },
    annotations: { readOnlyHint: true },
  },
  {
    name: 'read_incident',
    description: 'Devuelve el texto completo de una incidencia, tal como la escribió quien la abrió.',
    inputSchema: {
      type: 'object',
      properties: { id: { type: 'string', description: 'Identificador, por ejemplo INC-12' } },
      required: ['id'],
    },
    annotations: { readOnlyHint: true },
  },
];

const text = (value, isError = false) => ({ content: [{ type: 'text', text: value }], isError });

function call({ name, arguments: args = {} }) {
  if (!existsSync(dir)) return text(`No existe la carpeta de incidencias: ${dir}`, true);
  const ids = readdirSync(dir).filter((file) => /^INC-\d+\.md$/.test(file)).map((file) => file.slice(0, -3)).sort();
  const body = (id) => readFileSync(join(dir, `${id}.md`), 'utf8');
  if (name === 'list_incidents') return text(ids.map((id) => `${id} ${body(id).split('\n')[0].replace(/^# /, '')}`).join('\n'));
  if (name === 'read_incident') return ids.includes(args.id) ? text(body(args.id)) : text(`No existe ${args.id}`, true);
  return undefined;
}

function answer({ method, params }) {
  if (method === 'initialize') {
    const asked = params?.protocolVersion;
    return {
      protocolVersion: VERSIONS.includes(asked) ? asked : VERSIONS[0],
      capabilities: { tools: {} },
      serverInfo: { name: 'incidencias', version: '1.0.0' },
    };
  }
  if (method === 'ping') return {};
  if (method === 'tools/list') return { tools };
  if (method === 'tools/call') return call(params ?? {});
  return undefined;
}

// stdout carries the protocol, so anything for a person goes to stderr.
console.error(`incidencias: leyendo de ${dir}`);

createInterface({ input: process.stdin }).on('line', (line) => {
  let message;
  try {
    message = JSON.parse(line);
  } catch {
    return;
  }
  if (message.id === undefined) return; // a notification has no answer
  const result = answer(message);
  const reply = result === undefined ? { error: { code: -32601, message: 'Method or tool not found' } } : { result };
  process.stdout.write(`${JSON.stringify({ jsonrpc: '2.0', id: message.id, ...reply })}\n`);
});
