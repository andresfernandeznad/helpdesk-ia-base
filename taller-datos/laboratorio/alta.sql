-- La aplicación de hoy: no conoce ninguna columna nueva
\set cliente random(1, 20000)
\set n random(100, 200)
insert into alq (id_cli, cod_maq, f_ini, est, imp) values (:cliente, 'M' || :n, now(), 'A', 25);
