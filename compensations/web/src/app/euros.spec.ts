import { euros } from './euros';

it('writes cents as euros', () => {
  expect(euros(1250)).toBe('12,50 €');
});
