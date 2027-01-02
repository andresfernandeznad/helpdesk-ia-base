-- Invented data: 40 technicians, 5,000 customers and 24,060 visits, from 2 November to 31 December
insert into technicians (name)
select 'Técnico ' || n from generate_series(1, 40) n;

insert into customers (name, phone, postcode)
select 'Cliente ' || n, '600' || lpad(n::text, 6, '0'), (28000 + n % 55)::text
from generate_series(1, 5000) n;

-- Ten visits a day for each technician: every 45 minutes from 8:00 in Madrid
insert into visits (customer_id, technician_id, starts_at, minutes, travel)
select (day * 40 * 10 + technician * 10 + slot) % 5000 + 1, technician,
       (date '2026-11-02' + day + time '08:00' + slot * interval '45 minutes') at time zone 'Europe/Madrid', 30, 10
from generate_series(0, 59) day, generate_series(1, 40) technician, generate_series(0, 9) slot;

-- And the emergencies of the night: one a day, at 00:20 in Madrid
insert into visits (customer_id, technician_id, starts_at, minutes, travel, notes)
select day + 1, day % 40 + 1, (date '2026-11-02' + day + time '00:20') at time zone 'Europe/Madrid', 40, 15, 'Urgencia de noche'
from generate_series(0, 59) day;
