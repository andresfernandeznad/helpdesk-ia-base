create table sede (
    id_sede int primary key,
    nom text not null unique
);

create table stock (
    id_sede int not null references sede (id_sede),
    cod_maq text not null references maq (cod),
    uds int not null,
    primary key (id_sede, cod_maq)
);

insert into sede values (1, 'Centro'), (2, 'Norte'), (3, 'Polígono');

alter table maq add constraint maq_ubi_fk foreign key (ubi) references sede (id_sede);

-- Pasa unidades de una sede a otra
create function traspasar(p_maq text, p_de int, p_a int, p_uds int) returns void language plpgsql as $$
begin
    update stock set uds = uds - p_uds where id_sede = p_de and cod_maq = p_maq and uds >= p_uds;
    if not found then
        raise exception 'No hay % unidades de % en la sede %', p_uds, p_maq, p_de;
    end if;
    insert into stock (id_sede, cod_maq, uds) values (p_a, p_maq, p_uds)
    on conflict (id_sede, cod_maq) do update set uds = stock.uds + excluded.uds;
end $$;
