#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WWW="$ROOT/www"
BASE="${AIROBOT_RECOVERED_ASSETS:-/mnt/data/ai-robot-v2-recovered-assets/assets/www}"

required=(index.html cordova.js cordova_plugins.js css/styles.css js/apps.js js/bubble.js js/lighttools-bridge.js js/main.js js/wm.js js/screen-assist.js plugins/cordova-plugin-inappbrowser/www/inappbrowser.js plugins/lighttools-accessibility/www/lighttools.js tutorials/cara-pasang.mp4 quiz-ninja/index.html quiz-ninja/app.js)
for rel in "${required[@]}"; do
  [[ -f "$WWW/$rel" ]] || { echo "MISSING: www/$rel" >&2; exit 1; }
done

# Verify recovered assets byte-for-byte, excluding the two intentional integration
# points: index.html (launcher/menu) and js/apps.js (separate Quiz Ninja window).
if [[ -d "$BASE" ]]; then
  original=(cordova.js cordova_plugins.js css/styles.css js/bubble.js js/lighttools-bridge.js js/main.js js/wm.js plugins/cordova-plugin-inappbrowser/www/inappbrowser.js plugins/lighttools-accessibility/www/lighttools.js tutorials/cara-pasang.mp4)
  for rel in "${original[@]}"; do
    cmp -s "$BASE/$rel" "$WWW/$rel" || { echo "ORIGINAL ASSET CHANGED: $rel" >&2; exit 1; }
  done
  echo "PASS: recovered original assets preserved byte-for-byte (index.html and js/apps.js are intentional integration points)."
else
  echo "WARN: baseline extraction not mounted; only required-file checks ran."
fi

while IFS= read -r -d '' file; do
  node --check "$file"
done < <(find "$WWW" -type f -name '*.js' -print0)
echo "PASS: JavaScript syntax checks."
echo "NOTE: this script does not test Android native services or produce an APK."
