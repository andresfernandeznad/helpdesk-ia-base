-- What another program will email to the customer
create table messages (
    id bigint generated always as identity primary key,
    order_id bigint not null references orders (id),
    kind text not null,
    created_at timestamptz not null
);
