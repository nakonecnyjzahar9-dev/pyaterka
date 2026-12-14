#!/usr/bin/env bash
set -euo pipefail
out=pyaterka-2.1.1.jar
rm -rf build
rm -f "$out"
mkdir build
python3 resources.py
cp=$(find deps/libraries -name '*.jar' | paste -sd:)
java -jar deps/ecj*jar -21 -proc:none -encoding UTF-8 -cp "deps/cn.jar:deps/models.jar:deps/network.jar:deps/render.jar:deps/screen.jar:$(echo deps/fabric-*.jar deps/launcher/sponge*.jar|tr ' ' ':'):$cp" -d build src/*.java
java -Xmx1400m -jar deps/tiny*jar build "$out" deps/y.tiny named intermediary deps/cn.jar deps/models.jar deps/network.jar deps/render.jar deps/screen.jar $(find deps -maxdepth 1 -name 'fabric-*.jar') --ignoreConflicts
