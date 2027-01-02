-- Seis años de alquileres inventados. Siempre salen los mismos.
insert into maq (cod, descr, fam, precio_dia, ubi, extra)
select 'M' || lpad(n::text, 3, '0'),
       (array['Taladro', 'Lijadora', 'Hormigonera', 'Andamio', 'Generador'])[n % 5 + 1] || ' ' || n,
       (array['Perforación', 'Acabado', 'Obra', 'Altura', 'Energía'])[n % 5 + 1],
       8 + n % 40,
       case when n % 3 = 0 then 2 else 1 end,
       jsonb_build_object('marca', (array['Norvia', 'Kestrel', 'Obrador'])[n % 3 + 1])
           || case when n % 7 = 0 then '{}'::jsonb
                   when n % 11 = 0 then '{"revision": null}'::jsonb
                   else jsonb_build_object('revision', (date '2026-01-10' + n * 2)::text) end
           || case when n % 5 = 4 then jsonb_build_object('potencia_w', 1000 + n * 10) else '{}'::jsonb end
from generate_series(1, 200) n;

insert into stock (id_sede, cod_maq, uds)
select s, 'M' || lpad(n::text, 3, '0'), 5 + n % 6 from generate_series(1, 2) s, generate_series(1, 200) n;

insert into cli (nom, mail, tel, alta)
select 'Cliente ' || n,
       case when n % 50 = 0 then null else 'cliente' || n || '@example.com' end,
       '600' || lpad(n::text, 6, '0'),
       date '2020-01-01' + n % 2000
from generate_series(1, 20000) n;

-- Algunos se apuntaron dos veces
insert into cli (nom, mail, tel, alta)
select 'Cliente ' || n, case when n % 2 = 0 then 'Cliente' || n || '@Example.com' else ' cliente' || n || '@example.com' end,
       '600' || lpad(n::text, 6, '0'), date '2025-06-01'
from generate_series(101, 1201, 100) n;
insert into cli (nom, mail, tel, alta) values ('Cliente 101', 'CLIENTE101@example.com', '600000101', '2025-09-15');

insert into alq (id_cli, cod_maq, f_ini, f_fin, est, imp)
select (n * 7919::bigint) % 20000 + 1,
       'M' || lpad(((n * 31) % 200 + 1)::text, 3, '0'),
       timestamptz '2020-01-07 08:00+01' + n * interval '10 minutes',
       case when n > 299000 then null else timestamptz '2020-01-07 08:00+01' + n * interval '10 minutes' + (n % 9 + 1) * interval '1 day' end,
       case when n > 299000 then 'A' when n % 97 = 0 then 'X' else 'C' end,
       (n % 9 + 1) * (8 + (n * 31) % 40)
from generate_series(1, 300000) n;

-- Las segundas fichas también se han usado
insert into alq (id_cli, cod_maq, f_ini, f_fin, est, imp)
select id_cli, 'M010', timestamptz '2025-07-01 09:00+02' + (id_cli - 20000) * interval '1 minute', timestamptz '2025-07-09 09:00+02', 'C', 90
from cli where id_cli > 20000;

-- En 2022 se borraron fichas a mano
insert into alq (id_cli, cod_maq, f_ini, f_fin, est, imp)
select 90000 + n % 9, 'M020', timestamptz '2022-03-01 09:00+01' + n * interval '1 hour', timestamptz '2022-03-09 09:00+01', 'C', 120
from generate_series(1, 37) n;

-- Y alguna vez se teclearon las fechas al revés
update alq set f_ini = f_fin, f_fin = f_ini where id in (41007, 98765, 150003, 222222, 287654);

alter table pag disable trigger pag_cierra;
insert into pag (id_alq, fecha, imp, medio)
select id, coalesce(f_fin, f_ini), imp, (array['tarjeta', 'efectivo', 'transferencia'])[(id % 3 + 1)::int] from alq where est = 'C';
alter table pag enable trigger pag_cierra;

analyze;
