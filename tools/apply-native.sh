#!/usr/bin/env bash
# Terapkan kode native (hasil JADX + patch Mode Asisten) ke platforms/android setelah `cordova platform add android`.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APP="$ROOT/platforms/android/app"
SRC="$ROOT/native/android"
PKG_DIR="$APP/src/main/java/floating/one/ziro/tiktok"
[ -d "$APP" ] || { echo "platforms/android belum ada. Jalankan: npx cordova platform add android@13.0.0"; exit 1; }

mkdir -p "$PKG_DIR"
cp "$SRC"/java/floating/one/ziro/tiktok/*.java "$PKG_DIR"/   # menimpa MainActivity bawaan Cordova

RES="$APP/src/main/res"
if [ -f "$SRC/apk-resources/AndroidManifest.xml" ] && [ -d "$SRC/apk-resources/res" ]; then
  echo "Memakai resource asli dari APK"
  for d in "$SRC"/apk-resources/res/xml "$SRC"/apk-resources/res/drawable*; do
    [ -d "$d" ] && mkdir -p "$RES/$(basename "$d")" && cp -rn "$d"/. "$RES/$(basename "$d")"/
  done
  ORIG_MANIFEST="$SRC/apk-resources/AndroidManifest.xml"
else
  echo "Memakai fallback-res (ikon placeholder + konfigurasi aksesibilitas standar)"
  mkdir -p "$RES/xml" "$RES/drawable"
  cp -rn "$SRC"/fallback-res/xml/. "$RES/xml/"
  cp -rn "$SRC"/fallback-res/drawable/. "$RES/drawable/"
  ORIG_MANIFEST=""
fi

python3 - "$APP/src/main/AndroidManifest.xml" "$ORIG_MANIFEST" <<'PY'
import sys, copy
import xml.etree.ElementTree as ET
A = "http://schemas.android.com/apk/res/android"
ET.register_namespace("android", A)
gen_path, orig_path = sys.argv[1], sys.argv[2]
tree = ET.parse(gen_path); root = tree.getroot()
app = root.find("application")
q = lambda n: "{%s}%s" % (A, n)
have = {(e.tag, e.get(q("name"))) for e in root.iter() if e.get(q("name"))}

def add(parent, el):
    key = (el.tag, el.get(q("name")))
    if key not in have:
        parent.append(el); have.add(key)

if orig_path:
    o = ET.parse(orig_path).getroot()
    for el in o:
        if el.tag in ("uses-permission", "uses-feature", "queries"):
            add(root, copy.deepcopy(el))
    oapp = o.find("application")
    for el in oapp:
        if el.tag in ("service", "receiver", "provider"):
            add(app, copy.deepcopy(el))
        if el.tag == "activity" and el.get(q("name"), "").endswith("MainActivity"):
            for act in app.findall("activity"):
                if act.get(q("name"), "").endswith("MainActivity"):
                    for k in ("launchMode", "windowSoftInputMode", "exported", "taskAffinity"):
                        if el.get(q(k)) is not None:
                            act.set(q(k), el.get(q(k)))
else:
    for p in ("SYSTEM_ALERT_WINDOW", "INTERNET", "CAMERA", "READ_MEDIA_IMAGES", "READ_EXTERNAL_STORAGE"):
        e = ET.Element("uses-permission"); e.set(q("name"), "android.permission." + p); add(root, e)
    e = ET.Element("uses-permission"); e.set(q("name"), "android.permission.USE_EXACT_ALARM"); add(root, e)
    svc = ET.SubElement(app, "service")
    svc.set(q("name"), "floating.one.ziro.tiktok.LightToolsAccessibilityService")
    svc.set(q("exported"), "true")
    svc.set(q("permission"), "android.permission.BIND_ACCESSIBILITY_SERVICE")
    inf = ET.SubElement(svc, "intent-filter")
    ET.SubElement(inf, "action").set(q("name"), "android.accessibilityservice.AccessibilityService")
    md = ET.SubElement(svc, "meta-data")
    md.set(q("name"), "android.accessibilityservice"); md.set(q("resource"), "@xml/accessibility_service_config")
    rcv = ET.SubElement(app, "receiver")
    rcv.set(q("name"), "floating.one.ziro.tiktok.BubbleReviveReceiver"); rcv.set(q("exported"), "false")
    inf = ET.SubElement(rcv, "intent-filter")
    ET.SubElement(inf, "action").set(q("name"), "floating.one.ziro.tiktok.ACTION_REVIVE_BUBBLE")
tree.write(gen_path, encoding="utf-8", xml_declaration=True)
print("AndroidManifest digabung")
PY
echo "Native diterapkan."
