create table pag (
    id bigint generated always as identity primary key,
    id_alq bigint not null references alq (id),
    fecha timestamptz not null default now(),
    imp numeric(10, 2) not null,
    medio text not null
);

create index pag_id_alq_idx on pag (id_alq);

-- Un alquiler pagado del todo se cierra solo
create function cerrar_pagado() returns trigger language plpgsql as $$
begin
    update alq set est = 'C'
    where id = new.id_alq
      and est = 'A'
      and imp <= (select sum(imp) from pag where id_alq = new.id_alq);
    return new;
end $$;

create trigger pag_cierra after insert on pag for each row execute function cerrar_pagado();
