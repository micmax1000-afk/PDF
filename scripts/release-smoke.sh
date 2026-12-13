#!/bin/bash
# Prova della versione vera (release): si avvia, non è «debuggabile» e le prove automatiche non partono.
set -u
APK=${1:-app-release.apk}
PKG=com.micmax.pdf
adb uninstall $PKG >/dev/null 2>&1 || true
adb install "$APK" || { echo "::error::Non riesco a installare la versione vera"; exit 1; }
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity >/dev/null
sleep 6
adb shell pidof $PKG >/dev/null || { echo "::error::La versione vera si chiude all'avvio"; adb logcat -d -s AndroidRuntime:E | tail -40; exit 1; }

# con adb non si devono poter leggere i file dell'app
if adb shell dumpsys package $PKG | grep -q "pkgFlags=.*DEBUGGABLE"; then
  echo "::error::La versione vera e' debuggabile: con adb si leggono i dati dell'app"; exit 1
fi

# le prove automatiche non devono partire da fuori
adb shell am start -W -n $PKG/.MainActivity --es action selftest >/dev/null
sleep 8
if adb logcat -d -s PDF_SELFTEST:* | grep -q 'PDFEDIT_'; then
  echo "::error::Nella versione vera le prove automatiche si possono avviare da altre app"; exit 1
fi
echo "Versione vera: ok"
