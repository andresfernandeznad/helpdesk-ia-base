create table technicians (
  id   bigint generated always as identity primary key,
  name text not null
);

create table customers (
  id       bigint generated always as identity primary key,
  name     text not null,
  phone    text not null,
  postcode text not null
);

create table visits (
  id            bigint generated always as identity primary key,
  customer_id   bigint not null references customers,
  technician_id bigint not null references technicians,
  starts_at     timestamptz not null,
  minutes       integer not null check (minutes > 0),
  travel        integer not null check (travel >= 0),
  notes         text not null default ''
);

create index visits_by_start on visits (starts_at);
create index visits_by_technician on visits (technician_id, starts_at);
