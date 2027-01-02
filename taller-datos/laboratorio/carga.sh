#!/bin/sh
# Un rato de trabajo de la aplicación: 30 segundos, 4 conexiones y cinco pantallas distintas.
# Úsalo así, desde taller-datos:  docker compose exec postgres sh laboratorio/carga.sh
cd "$(dirname "$0")/carga" || exit 1
# "prepared" manda los valores aparte, como hacen las aplicaciones
pgbench --no-vacuum --client=4 --time="${1:-30}" --protocol=prepared \
  -f abiertos.sql@160 -f historial.sql@200 -f maquina.sql@240 -f dia.sql@240 -f cierre.sql@1 \
  | grep -E 'number of (transactions actually|failed)|latency average = [0-9.]+ ms$' | head -3
