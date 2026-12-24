#!/bin/bash
# Builds ../Starcrest.apk with Ubuntu's own packages:
#   apt install android-sdk-platform-23 aapt apksigner zipalign dalvik-exchange default-jdk-headless
# Needs starcrest.keystore and starcrest.pass in this folder (not in the repo). Android only installs
# an update over the old app if it is signed with the same key.
set -e; cd "$(dirname "$0")"
J=/usr/lib/android-sdk/platforms/android-23/android.jar
[ -f starcrest.keystore ] && [ -f starcrest.pass ] || { echo "Put starcrest.keystore and starcrest.pass in this folder first."; exit 1; }
rm -rf out assets; mkdir -p out/classes assets
cp -r ../index.html ../manifest.webmanifest ../fonts ../icons assets/
javac -nowarn -source 8 -target 8 -bootclasspath $J -d out/classes src/app/starcrest/*.java
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/classes
aapt package -f -M AndroidManifest.xml -S res -A assets -I $J -F out/raw.apk
(cd out && aapt add raw.apk classes.dex >/dev/null)
zipalign -f 4 out/raw.apk out/aligned.apk
apksigner sign --ks starcrest.keystore --ks-pass file:starcrest.pass --min-sdk-version 26 --out ../Starcrest.apk out/aligned.apk
rm -f ../Starcrest.apk.idsig
apksigner verify --min-sdk-version 26 -v ../Starcrest.apk | head -5
