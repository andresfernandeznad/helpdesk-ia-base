-- El parte de la mañana
\set d random(1, 1800)
select est, count(*) from alq
where f_ini >= date '2020-02-01' + :d::int and f_ini < date '2020-02-02' + :d::int group by est;
