#!/usr/bin/env bash
# Monta o APK sem Android Studio. Precisa de: JDK 17+, git, zip. As ferramentas vêm de repositórios públicos.
set -euo pipefail
cd "$(dirname "$0")"
F=.ferramentas; mkdir -p "$F"
pega() { # repositório pasta filtro
  [ -d "$F/$2" ] && return
  git clone -q --depth 1 --filter=blob:none --no-checkout "https://github.com/$1" "$F/$2"
  git -C "$F/$2" sparse-checkout set --no-cone "$3"; git -C "$F/$2" checkout -q
}
pega Sable/android-platforms plataformas '/android-29/android.jar'
pega iBotPeaches/Apktool apktool '/brut.apktool/apktool-lib/src/main/resources/prebuilt/linux/aapt2'
pega aosp-mirror/platform_dalvik dalvik '/dx/src/*'
AJ=$F/plataformas/android-29/android.jar
AAPT=$F/apktool/brut.apktool/apktool-lib/src/main/resources/prebuilt/linux/aapt2; chmod +x "$AAPT"
if [ ! -d "$F/dx" ]; then mkdir "$F/dx"; find "$F/dalvik/dx/src" -name '*.java' > "$F/dx.txt"; javac -nowarn -d "$F/dx" "@$F/dx.txt" 2>/dev/null; fi
rm -rf saida; mkdir -p saida/cls
"$AAPT" compile --dir res -o saida/res.zip
"$AAPT" link -o saida/base.apk -I "$AJ" --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 29 saida/res.zip
javac -nowarn -source 8 -target 8 -encoding UTF-8 -bootclasspath "$AJ" -d saida/cls src/br/foco/*.java
java -cp "$F/dx" com.android.dx.command.Main --dex --min-sdk-version=26 --output=saida/classes.dex saida/cls
cp saida/base.apk saida/foco-projetor.apk; (cd saida && zip -q -X foco-projetor.apk classes.dex)
# Chave local, criada na primeira vez. Não é a mesma do APK publicado: para trocar um pelo outro, desinstale antes.
[ -f chave.jks ] || keytool -genkeypair -keystore chave.jks -storepass focoprojetor -keypass focoprojetor -alias foco -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Foco Projetor local'
jarsigner -keystore chave.jks -storepass focoprojetor -sigalg SHA256withRSA -digestalg SHA-256 saida/foco-projetor.apk foco > /dev/null
echo "Pronto: saida/foco-projetor.apk"
