#!/usr/bin/env bash
# Sampler soak/rotasi (read-only): PSS, heap, Views, Activities, suhu baterai.
# Pakai: bash scripts/soak_sample.sh <package> <interval_s> <out.csv> [max_samples]
# Satu HP terhubung (atau set ANDROID_SERIAL). Hentikan dengan Ctrl-C. Tidak mengirim perintah cloud.
set -u
PKG="${1:?package}"; INTERVAL="${2:?interval_s}"; OUT="${3:?out.csv}"; MAX="${4:-0}"
WARN_C=42
echo "time,total_pss_kb,java_heap_kb,native_heap_kb,views,activities,battery_temp_c,warn" > "$OUT"
n=0
while :; do
  ts=$(date -u +%Y-%m-%dT%H:%M:%SZ)
  pid=$(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')
  if [ -z "$pid" ]; then
    echo "$ts,,,,,,,PROCESS_ABSENT" >> "$OUT"
    echo "Proses $PKG tidak ada pada $ts; periksa logcat/dropbox sebelum memulai ulang." >&2
    exit 2
  fi
  mem=$(adb shell dumpsys meminfo "$PKG" 2>/dev/null | tr -d '\r')
  pss=$(printf '%s\n' "$mem" | sed -n 's/.*TOTAL PSS: *\([0-9]\+\).*/\1/p' | head -1)
  [ -z "$pss" ] && pss=$(printf '%s\n' "$mem" | awk '$1=="TOTAL"{print $2; exit}')
  jheap=$(printf '%s\n' "$mem" | awk '$1=="Java" && $2=="Heap:"{print $3; exit}')
  nheap=$(printf '%s\n' "$mem" | awk '$1=="Native" && $2=="Heap:"{print $3; exit}')
  views=$(printf '%s\n' "$mem" | awk '$1=="Views:"{print $2; exit}')
  acts=$(printf '%s\n' "$mem" | awk '$1=="Activities:"{print $2; exit}')
  # dumpsys battery: "temperature: 355" = persepuluh derajat C
  traw=$(adb shell dumpsys battery 2>/dev/null | tr -d '\r' | awk -F': *' '$1 ~ /temperature/{print $2; exit}')
  temp=""; warn=""
  if [ -n "$traw" ]; then
    temp=$(awk -v t="$traw" 'BEGIN{printf "%.1f", t/10}')
    if awk -v t="$temp" -v w="$WARN_C" 'BEGIN{exit !(t>w)}'; then warn="TEMP_OVER_${WARN_C}C"; fi
  fi
  echo "$ts,$pss,$jheap,$nheap,$views,$acts,$temp,$warn" | tee -a "$OUT"
  n=$((n+1))
  if [ "$MAX" -gt 0 ] && [ "$n" -ge "$MAX" ]; then break; fi
  sleep "$INTERVAL"
done
