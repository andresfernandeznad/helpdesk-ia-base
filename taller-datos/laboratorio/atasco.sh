#!/bin/sh
# «La aplicación no responde»: cuatro sesiones enganchadas durante diez minutos, o hasta que pulses Ctrl+C.
# Úsalo así, desde taller-datos:  docker compose exec postgres sh laboratorio/atasco.sh
# No leas el resto todavía: el ejercicio es averiguarlo desde otra terminal.
end() { trap - INT TERM EXIT; kill 0; }
trap end INT TERM EXIT

(echo "begin; update stock set uds = uds - 1 where id_sede = 1 and cod_maq = 'M042';"; sleep 600) \
  | PGAPPNAME=oficina psql -q &
sleep 1
PGAPPNAME=mostrador-1 psql -q -c "begin; update stock set uds = uds - 1 where id_sede = 1 and cod_maq = 'M042'; rollback" &
sleep 1
PGAPPNAME=mantenimiento psql -q -c "begin; alter table stock add column nota text; rollback" &
sleep 1
PGAPPNAME=mostrador-2 psql -q -o /dev/null -c "select uds from stock where id_sede = 2 and cod_maq = 'M007'" \
  && echo "El mostrador 2 ya ha visto las existencias." &

echo "El mostrador 2 lleva un rato esperando para ver unas existencias. Averigua por qué desde otra terminal."
wait %4
echo "Atasco resuelto. Pulsa Ctrl+C para terminar."
wait
