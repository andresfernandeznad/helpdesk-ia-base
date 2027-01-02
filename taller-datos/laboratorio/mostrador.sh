#!/bin/sh
# El mostrador trabaja mientras tú migras: unas 40 escrituras por segundo y, cada poco, un informe que tarda.
# Úsalo así, desde taller-datos:  docker compose exec postgres sh laboratorio/mostrador.sh 300
# Al acabar el tiempo dice cuántas escrituras han tardado más de un segundo. Tienen que ser cero.
# Con Ctrl+C se cierra sin resumen.
# Si sale una línea con ERROR, has roto una escritura de la aplicación.
cd "$(dirname "$0")" || exit 1
( while :; do
    PGAPPNAME=contabilidad psql -q -o /dev/null -c "begin; select count(*) from alq; select pg_sleep(4); commit"
    sleep 2
  done ) &
report=$!
trap 'kill $report 2>/dev/null' EXIT
trap : INT
PGAPPNAME=mostrador pgbench --no-vacuum --client=8 --rate=40 --latency-limit=1000 --time="${1:-300}" --progress=5 \
  -f alta.sql -f correccion.sql 2>&1 | grep -E --line-buffered 'progress|actually|above the|ERROR'
