create table cli (
    id_cli serial primary key,
    nom text not null,
    mail text,
    tel text,
    alta date not null default current_date
);

create table maq (
    cod text primary key,
    descr text not null,
    fam text not null,
    precio_dia numeric(8, 2) not null,
    ubi int not null,
    extra jsonb not null default '{}'
);

create table alq (
    id bigint generated always as identity primary key,
    id_cli int not null,
    cod_maq text not null references maq (cod),
    f_ini timestamptz not null,
    f_fin timestamptz,
    est char(1) not null default 'A',
    imp numeric(10, 2) not null
);

create index alq_cod_maq_idx on alq (cod_maq);
create index maq_cod_idx on maq (cod);
