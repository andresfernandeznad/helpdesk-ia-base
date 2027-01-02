-- El cierre que pide contabilidad
select date_trunc('year', p.fecha) as anio, p.medio, a.cod_maq, sum(p.imp), count(distinct a.id_cli)
from pag p join alq a on a.id = p.id_alq group by 1, 2, 3 order by 1, 2, 3;
