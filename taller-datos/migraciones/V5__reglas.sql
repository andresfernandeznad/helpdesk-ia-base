-- Pendiente de aplicar: falla en la base de datos de verdad
alter table alq add constraint alq_cli_fk foreign key (id_cli) references cli (id_cli);

create unique index cli_mail_uq on cli (lower(trim(mail)));
