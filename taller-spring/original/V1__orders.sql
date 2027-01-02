create table parts (
    id bigint generated always as identity primary key,
    code text not null unique,
    name text not null,
    supplier_name text not null,
    price numeric(10, 2) not null,
    stock int not null,
    version int not null default 0
);

create table orders (
    id bigint generated always as identity primary key,
    customer text not null,
    status text not null,
    created_at timestamptz not null,
    confirmed_at timestamptz
);

create table order_lines (
    id bigint generated always as identity primary key,
    order_id bigint not null references orders (id),
    part_id bigint not null references parts (id),
    quantity int not null check (quantity > 0),
    price numeric(10, 2) not null
);
