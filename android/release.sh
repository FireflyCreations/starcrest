#!/bin/bash
# Releases a new Android app: raises the version, builds, and pushes it where phones look for updates.
#   ./release.sh "What changed, in one line"
# Only needed when something in android/ changes. Game changes reach the app by themselves.
set -e; cd "$(dirname "$0")"
NOTES="${1:?Say what changed, in one line}"
[ -f starcrest.keystore ] && [ -f starcrest.pass ] || { echo "Put starcrest.keystore and starcrest.pass in this folder first."; exit 1; }
git pull -q --ff-only origin main
CODE=$(( $(sed -n 's/.*versionCode="\([0-9]*\)".*/\1/p' AndroidManifest.xml) + 1 )); NAME="1.$((CODE-1))"
sed -i "s/versionCode=\"[0-9]*\"/versionCode=\"$CODE\"/;s/versionName=\"[^\"]*\"/versionName=\"$NAME\"/" AndroidManifest.xml
./build.sh
python3 - "$CODE" "$NAME" "$NOTES" <<'P'
import sys,json,hashlib
json.dump({"code":int(sys.argv[1]),"name":sys.argv[2],"notes":sys.argv[3],"sha256":hashlib.sha256(open("../Starcrest.apk","rb").read()).hexdigest()},open("latest.json","w"),ensure_ascii=False)
P
git add AndroidManifest.xml latest.json ../Starcrest.apk
git commit -qm "Android app $NAME: $NOTES" ${TRAILER:+-m "$TRAILER"}; git push origin HEAD:main
