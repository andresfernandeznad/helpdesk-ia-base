#!/usr/bin/env bash
# Runs inside taller-java/build-roto of the learner. Explains each problem as a GitHub annotation.
# Usage: check-broken-build.sh <folder with the original test>
set -uo pipefail
title='El build roto | package'
fail() { echo "::error title=$title::$1"; exit 1; }

rm -rf target
mvn --batch-mode --no-transfer-progress package || fail 'mvn package no termina. Busca el primer error de la salida, no el último.'
grep -qs '<testcase' target/surefire-reports/TEST-*.xml || fail 'El build pasa, pero no ejecuta ningún test.'

cp -r "$1"/. .
mvn --batch-mode --no-transfer-progress package || fail 'La etiqueta no sale como debe, o el test original no pasa.'
output=$(java -jar target/etiquetas.jar 2>&1) || fail "java -jar target/etiquetas.jar falla: ${output//$'\n'/%0A}"
[ "$output" = 'Talleres Vega &amp; HijosCentro' ] || fail "java -jar target/etiquetas.jar escribe otra cosa: ${output//$'\n'/%0A}"
