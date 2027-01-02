create index alq_maq_fecha_idx on alq (cod_maq, f_ini);
create index alq_f_ini_idx on alq (f_ini);

-- Lo que enseña la pantalla del mostrador
create view v_abiertos as
select a.id, c.nom, c.tel, m.descr, a.f_ini
from alq a
join cli c on c.id_cli = a.id_cli
join maq m on m.cod = a.cod_maq
where a.est = 'A';
