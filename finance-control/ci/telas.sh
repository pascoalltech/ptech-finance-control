#!/bin/bash
# Instala o APK no emulador, abre cada tela com dados de demonstração e tira prints.
set -x
PKG=br.pascoalltech.financecontrol
APK=${1:-app/build/outputs/apk/release/app-release.apk}
mkdir -p telas
adb install -r "$APK" || exit 0
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb logcat -c
for r in inicio gastos invest metas relatorios config calc lanc; do
  adb shell am start -S -W -n $PKG/.MainActivity --ez demo true --es rota $r
  sleep 7
  adb exec-out screencap -p > telas/$r.png
  if [ "$r" = "inicio" ] || [ "$r" = "relatorios" ] || [ "$r" = "invest" ]; then
    adb shell input swipe 540 1800 540 500 400; sleep 2
    adb exec-out screencap -p > telas/$r-2.png
    adb shell input swipe 540 1800 540 500 400; sleep 2
    adb exec-out screencap -p > telas/$r-3.png
  fi
done
# Aba calendário e orçamento de Gastos
adb shell am start -S -W -n $PKG/.MainActivity --ez demo true --es rota gastos
sleep 6
adb shell input tap 540 330; sleep 2
adb exec-out screencap -p > telas/gastos-calendario.png
adb shell input tap 900 330; sleep 2
adb exec-out screencap -p > telas/gastos-orcamento.png
adb logcat -d > telas/logcat.txt
grep -E "FATAL|AndroidRuntime|Process: $PKG" -A25 telas/logcat.txt > telas/crash.txt || true
echo "fim"
