-- La ficha de un cliente: sus últimos alquileres
\set cliente random(1, 20000)
select id, cod_maq, f_ini, f_fin, est, imp from alq where id_cli = :cliente order by f_ini desc limit 10;
