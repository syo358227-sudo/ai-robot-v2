#!/usr/bin/env bash
set -euo pipefail
if [[ $# -lt 1 ]]; then
  echo "Pemakaian: $0 /path/ke/aplikasi.apk [folder-output]" >&2
  exit 2
fi
APK="$1"
OUT="${2:-native-decompiled}"
if [[ ! -f "$APK" ]]; then echo "APK tidak ditemukan: $APK" >&2; exit 2; fi
if ! command -v jadx >/dev/null 2>&1; then
  echo "JADX belum terpasang. Pasang JADX CLI lalu ulangi perintah ini." >&2
  exit 127
fi
mkdir -p "$OUT"
jadx --show-bad-code --no-res -d "$OUT" "$APK"
echo "Source hasil dekompilasi disimpan di: $OUT"
echo "Fokus tinjauan: floating/one/ziro/tiktok/{MainActivity,AndroidBridge,BubbleManager,FeatureOverlayManager,KeyboardOverlayManager,LightToolsAccessibilityService}.java"
echo "Hasil dekompilasi perlu ditinjau dan diuji; jangan langsung dianggap setara source asli."
