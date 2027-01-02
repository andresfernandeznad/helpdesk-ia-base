-- Three years of invented tickets for the operator of the guide, to try your queries in psql.
-- It needs your V1 migration. Run it as the guide says. It adds 200,000 tickets each time.
insert into agents (name, email)
select name, lower(name) || '@example.com' from (values ('Ana'), ('Luis'), ('Eva')) as people (name)
on conflict do nothing;

with generated as (
    insert into tickets (category, town, description, status, assignee_id, created_at, closed_at)
    select case n % 4 when 0 then 'OUTAGE' when 1 then 'BILLING' else 'QUESTION' end,
           case when n % 10 < 7 then 'Villanueva' else 'Pueblo ' || n % 50 end,
           'Aviso de ejemplo ' || n,
           case when n % 401 = 1 then 'OPEN' when n % 401 = 2 then 'IN_PROGRESS' else 'CLOSED' end,
           case when n % 401 = 2 then (select id from agents order by id offset (n / 401) % 5 % 3 limit 1) end,
           now() - n * interval '8 minutes',
           case when n % 401 in (1, 2) then null else now() - n * interval '8 minutes' + interval '5 minutes' end
    from generate_series(1, 200000) as n
    returning id, created_at, status
)
insert into ticket_events (ticket_id, type, created_at)
select id, case when status = 'CLOSED' or random() < 0.5 then 'REPLY' else 'NOTE' end, created_at + interval '4 minutes'
from generated;

analyze;
