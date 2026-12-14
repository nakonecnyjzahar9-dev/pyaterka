#!/usr/bin/env bash
# Run from the extracted source directory.
set -euo pipefail
mkdir -p deps
cd deps
function pyaterka_download {
  if [ ! -s "$2" ]; then
    curl -fsSL --retry 3 "$1" -o "$2.tmp"
    mv "$2.tmp" "$2"
  fi
}
for artifact in net/fabricmc/tiny-remapper/0.10.4/tiny-remapper-0.10.4-fat.jar net/fabricmc/intermediary/1.21.1/intermediary-1.21.1-v2.jar net/fabricmc/yarn/1.21.1+build.3/yarn-1.21.1+build.3-v2.jar net/fabricmc/fabric-api/fabric-api/0.116.1+1.21.1/fabric-api-0.116.1+1.21.1.jar net/fabricmc/fabric-loader/0.16.14/fabric-loader-0.16.14.jar; do
  pyaterka_download "https://maven.fabricmc.net/$artifact" "${artifact##*/}"
done
pyaterka_download https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.39.0/ecj-3.39.0.jar ecj-3.39.0.jar
pyaterka_download https://piston-data.mojang.com/v1/objects/59353fb40c36d304f2035d51e7d6e6baa98dc05c/server.jar server.jar
echo '59353fb40c36d304f2035d51e7d6e6baa98dc05c  server.jar' | sha1sum -c -
unzip -oq server.jar 'META-INF/libraries/*' 'META-INF/versions/*'
cp -r META-INF/libraries META-INF/versions .
unzip -p intermediary*jar mappings/mappings.tiny >i.tiny
unzip -p yarn*jar mappings/mappings.tiny >y.tiny
unzip -oq fabric-api-0*jar 'META-INF/jars/*'
for x in META-INF/jars/fabric-{lifecycle-events,command-api-v2,events-interaction,api-base}*; do java -jar tiny*jar "$x" "$(basename "$x")" y.tiny intermediary named; done
pyaterka_download https://piston-data.mojang.com/v1/objects/30c73b1c5da787909b2f73340419fdf13b9def88/client.jar client.jar
echo '30c73b1c5da787909b2f73340419fdf13b9def88  client.jar' | sha1sum -c -
mkdir -p launcher
pyaterka_download 'https://maven.fabricmc.net/net/fabricmc/sponge-mixin/0.15.5+mixin.0.8.7/sponge-mixin-0.15.5+mixin.0.8.7.jar' 'launcher/sponge-mixin-0.15.5+mixin.0.8.7.jar'
java -Xmx1400m -jar tiny*jar client.jar ci.jar i.tiny official intermediary
java -Xmx1400m -jar tiny*jar ci.jar cn.jar y.tiny intermediary named
java -jar tiny*jar META-INF/jars/fabric-model-loading-api-v1-*.jar models.jar y.tiny intermediary named
java -jar tiny*jar META-INF/jars/fabric-networking-api-v1-*.jar network.jar y.tiny intermediary named
java -jar tiny*jar META-INF/jars/fabric-rendering-v1-*.jar render.jar y.tiny intermediary named
java -jar tiny*jar META-INF/jars/fabric-screen-api-v1-*.jar screen.jar y.tiny intermediary named
