import { PickupsClient } from './client.ts';

const client = new PickupsClient();
const [order, value] = process.argv.slice(2);

try {
  if (order === 'pedir' && value) {
    console.log(await client.register(JSON.parse(value)));
  } else if (order === 'ver' && value) {
    console.log(await client.find(value));
  } else if (order === 'anular' && value) {
    const pickup = await client.cancel(value);
    console.log(`Anulada: ${pickup.reference}`);
  } else {
    console.log('Uso: node src/main.ts pedir <json> | ver <referencia> | anular <referencia>');
  }
} catch (error) {
  console.error(error instanceof Error ? error.message : error);
  process.exitCode = 1;
}
