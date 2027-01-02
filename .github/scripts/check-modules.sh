#!/usr/bin/env bash
# Runs inside taller-java/varios-modulos of the learner. Explains each problem as a GitHub annotation.
# Usage: check-modules.sh <folder with the original test>
set -uo pipefail
title='Varios módulos | build'
fail() { echo "::error title=$title::$1"; exit 1; }

mvn --batch-mode --no-transfer-progress clean test || fail 'mvn clean test no termina en la raíz de varios-modulos.'
[ -f notices/pom.xml ] || fail 'No hay un módulo notices.'
# The version inside <parent> is mandatory; the one of a dependency is not.
child_version() { sed '/<parent>/,/<\/parent>/d' "$1" | sed -n '/<dependencies>/,/<\/dependencies>/p' | grep -q '<version>'; }
if child_version notices/pom.xml || child_version reports/pom.xml || child_version rules/pom.xml; then
  fail 'Un módulo hijo escribe una versión que ya decide el padre.'
fi
[ -f mvnw ] && [ -f .mvn/wrapper/maven-wrapper.properties ] || fail 'Falta Maven Wrapper en la raíz de varios-modulos.'

ls notices/target/surefire-reports/TEST-*.xml > /dev/null 2>&1 || fail 'El módulo notices no tiene ningún test tuyo.'

cp -r "$1"/. .
output=$(mvn --batch-mode --no-transfer-progress -pl notices -am test 2>&1); code=$?
echo "$output"
[ $code -eq 0 ] || fail 'El módulo notices no pasa el test original con -pl notices -am.'
ls notices/target/surefire-reports/TEST-*OriginalNoticeTest.xml > /dev/null 2>&1 || fail 'mvn -pl notices -am test no ejecuta los tests de notices.'
