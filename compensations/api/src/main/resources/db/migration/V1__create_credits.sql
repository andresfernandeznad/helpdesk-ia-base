create table customers (
  id        bigint generated always as identity primary key,
  name      text not null,
  fee_cents integer not null check (fee_cents > 0)
);

create table outages (
  id          bigint generated always as identity primary key,
  customer_id bigint not null references customers,
  started_at  timestamptz not null,
  ended_at    timestamptz check (ended_at > started_at)
);

-- The month is always its first day. One credit for each customer and month.
create table credits (
  id           bigint generated always as identity primary key,
  customer_id  bigint not null references customers,
  month        date not null check (extract(day from month) = 1),
  amount_cents integer not null check (amount_cents > 0),
  approved_at  timestamptz,
  unique (customer_id, month)
);
