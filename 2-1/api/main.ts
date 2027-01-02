// npm run api: the stand-in API with sample data, on http://localhost:4300
import { FakeApi, PASSWORD } from './api.ts';

const api = new FakeApi();
const towns = ['Villanueva', 'Villar', 'Robledo', 'El Soto'];
for (let i = 0; i < 45; i++) {
  api.add({
    town: towns[i % towns.length],
    category: (['OUTAGE', 'OUTAGE', 'BILLING', 'QUESTION'] as const)[i % 4],
    status: (['OPEN', 'OPEN', 'IN_PROGRESS', 'CLOSED'] as const)[(i * 7) % 4],
    assignee: [null, 'luis@example.com', 'eva@example.com'][i % 3],
    description: ['Sin fibra desde anoche', 'Internet va muy lento por las tardes', 'La factura no cuadra', '¿Llega la fibra a mi calle?'][i % 4],
  });
}
// A slow answer, as in the street: without it, the loading state is never seen
api.troubles.push({ when: () => true, times: Infinity, delay: 300 });
await api.listen(4300);
console.log(`API de mentira en http://localhost:4300. Entra con ana@example.com (coordina), luis@example.com o eva@example.com. Contraseña: ${PASSWORD}`);
