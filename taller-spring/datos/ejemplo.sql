-- Invented data: 300 parts, 5,000 orders and 40,000 lines. Load it after the application has started once.
insert into parts (code, name, supplier_name, price, stock)
select 'P-' || lpad(n::text, 4, '0'),
       (array['Filtro', 'Correa', 'Rodamiento', 'Junta', 'Sensor'])[n % 5 + 1] || ' ' || n,
       (array['Norte Componentes', 'norte componentes ', 'Talleres Ría', 'Kestrel', 'KESTREL'])[n % 5 + 1],
       5 + n % 90, 1000
from generate_series(1, 300) n;

insert into agreements values ('Talleres Ruiz', 10), ('Flota Sur', 25);

insert into orders (customer, status, created_at, confirmed_at)
select (array['Talleres Ruiz', 'Flota Sur', 'Autos Lena', 'Mecánica Oria', 'Garaje 12'])[n % 5 + 1],
       case when n % 8 = 0 then 'PENDING' else 'CONFIRMED' end,
       now() - (5001 - n) * interval '20 minutes',
       case when n % 8 = 0 then null else now() - (5001 - n) * interval '20 minutes' + interval '1 hour' end
from generate_series(1, 5000) n;

insert into order_lines (order_id, part_id, quantity, price)
select o, p.id, 1 + o % 4, p.price
from generate_series(1, 5000) o cross join generate_series(0, 7) k
join parts p on p.id = (o * 7 + k * 37) % 300 + 1;

update orders set total = (select sum(quantity * price) from order_lines where order_id = orders.id);
analyze;
