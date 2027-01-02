import { euros } from './euros';

it('los importes se leen bien', () => {
  expect([0, 7, 1205, 1250, 400].map(euros)).toEqual(['0,00 €', '0,07 €', '12,05 €', '12,50 €', '4,00 €']);
});
