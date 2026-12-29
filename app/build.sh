#!/bin/bash
# baut masterarbeit.apk ohne Gradle: aapt2, javac, d8, zipalign, apksigner
set -e; cd "$(dirname "$0")"; T=${TOOLS:-/home/user/tools}; export KEY=${KEY:-/mnt/project-files/app/signatur.jks}; K=$KEY; export JAVA_TOOL_OPTIONS=
python3 - "$1" <<'P'
import re,sys
s=open(sys.argv[1]).read()
s=re.sub(r'<link rel="stylesheet" href="https://fonts[^>]*>',"<style>@font-face{font-family:Inter;font-weight:400 600;src:url(inter.woff2)}@font-face{font-family:'Inter Tight';font-weight:300 600;src:url(intertight.woff2)}</style>",s)
open('assets/index.html','w').write(s)
P
rm -rf out; mkdir -p out/gen out/cls
aapt2 compile --dir res -o out/res.zip
aapt2 link -o out/a.apk -I $T/android.jar --manifest AndroidManifest.xml --java out/gen -A assets out/res.zip
javac -nowarn -source 11 -target 11 -encoding UTF-8 -cp $T/android.jar -d out/cls $(find src out/gen -name '*.java') 2>&1 | grep -v -i '^warning\|^Note\|^[0-9]* warn' || true
java -cp $T/r8.jar com.android.tools.r8.D8 --release --min-api 26 --lib $T/android.jar --output out $(find out/cls -name '*.class')
(cd out && zip -qj a.apk classes.dex)
zipalign -f -p 4 out/a.apk out/b.apk
apksigner sign --ks $K --ks-pass file:${KEY%.jks}.pass --out out/masterarbeit.apk out/b.apk
apksigner verify --print-certs -v out/masterarbeit.apk | head -8; ls -l out/masterarbeit.apk
