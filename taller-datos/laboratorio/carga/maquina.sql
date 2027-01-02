-- Lo que se alquiló una máquina en un mes
\set n random(100, 200)
select count(*), sum(imp) from alq where cod_maq = 'M' || :n and f_ini >= '2024-03-01' and f_ini < '2024-04-01';
