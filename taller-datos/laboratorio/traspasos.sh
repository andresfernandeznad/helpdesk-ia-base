#!/bin/sh
# Ocho personas traspasan las mismas tres máquinas entre Centro y Norte, cada una en un sentido, durante 20 segundos.
# Úsalo así, desde taller-datos:  docker compose exec postgres sh laboratorio/traspasos.sh
cd "$(dirname "$0")" || exit 1
psql -q -c "update stock set uds = 100000 where id_sede in (1, 2) and cod_maq in ('M001', 'M002', 'M003')"
pgbench --no-vacuum --client=8 --time="${1:-20}" --failures-detailed -f traspaso.sql | grep -E 'actually|deadlock'
psql -q -c "select cod_maq, sum(uds) as unidades from stock where cod_maq in ('M001', 'M002', 'M003') group by 1 order by 1"
