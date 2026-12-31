#!/usr/bin/env bash
# Testa no computador, com um ADB simulado: conexão, assinatura, pulso do motor e página. Precisa de python3 + cryptography.
set -euo pipefail
cd "$(dirname "$0")"; [ -d saida/cls ] || ./montar.sh
AJ=.ferramentas/plataformas/android-29/android.jar
mkdir -p /tmp/foco-teste/motor0 saida/testes; echo x > /tmp/foco-teste/motor0/motor_ctrl
python3 testes/adb_simulado.py auth & P=$!; trap 'kill $P' EXIT; sleep 1
javac -nowarn -cp "saida/cls:$AJ" -d saida/testes testes/T.java
java -cp "saida/testes:saida/cls:$AJ" br.foco.T
