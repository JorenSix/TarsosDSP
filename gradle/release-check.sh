#!/usr/bin/env bash
set -euo pipefail
version=$(sed -n 's/^version=//p' gradle.properties)
repo=build/staging/be/tarsos/dsp
out=build/release
mkdir -p "$out" build/consumer
for module in core jvm; do
    dir="$repo/$module/$version"
    cp "$dir/$module-$version"{,-sources,-javadoc}.jar "$out/"
    test -s "$dir/$module-$version.pom"
    test -s "$dir/$module-$version.module"
done
cp examples/build/libs/examples-all.jar "$out/tarsosdsp-examples-$version.jar"
for jar in "$out"/*.jar; do
    unzip -p "$jar" META-INF/LICENSE > /dev/null
    unzip -p "$jar" META-INF/MANIFEST.MF | tr -d '\r' | grep -Fx "Build-Version: $version"
done
java -Djava.awt.headless=true -jar "$out/tarsosdsp-examples-$version.jar" list | grep feature_extractor
(cd "$out" && shasum -a 256 *.jar > SHA256SUMS)
awk -v v="${version%-SNAPSHOT}" '/^## / { if (emit) exit; emit=($2==v); next } emit' CHANGELOG.md > build/notes.md
if [[ $version != *-SNAPSHOT ]]; then test -s build/notes.md; fi

# Resolve jvm alone, using the staged POM and its transitive core dependency.
cat > build/consumer/settings.gradle <<'GRADLE'
rootProject.name = 'consumer'
GRADLE
cat > build/consumer/build.gradle <<'GRADLE'
plugins { id 'application' }
repositories { maven { url = file('../staging'); metadataSources { mavenPom(); ignoreGradleMetadataRedirection() } } }
dependencies { implementation "be.tarsos.dsp:jvm:${releaseVersion}" }
java.toolchain.languageVersion = JavaLanguageVersion.of(11)
application.mainClass = 'Consumer'
sourceSets.main.java.srcDirs = ['src']
GRADLE
mkdir -p build/consumer/src
cat > build/consumer/src/Consumer.java <<'JAVA'
import be.tarsos.dsp.effects.FlangerEffect;
import be.tarsos.dsp.io.jvm.AudioDispatcherFactory;
public class Consumer {
    public static void main(String[] args) throws Exception {
        FlangerEffect effect = new FlangerEffect(0.01, 0.5, 8000, 1);
        effect.setDry(0.25);
        var audio = AudioDispatcherFactory.fromFloatArray(new float[64], 8000, 32, 0);
        audio.addAudioProcessor(effect);
        audio.run();
    }
}
JAVA
./gradlew -p build/consumer --offline -PreleaseVersion="$version" run

# Compile once against the last published 2.x API and link against the candidate.
mkdir -p build/compat
for module in core jvm; do
    curl -fsS --retry 3 "https://mvn.0110.be/releases/be/tarsos/dsp/$module/2.5/$module-2.5.jar" \
        -o "build/compat/$module.jar"
done
javac --release 11 -cp 'build/compat/*' -d build/compat build/consumer/src/Consumer.java
java -cp "build/compat:$out/core-$version.jar:$out/jvm-$version.jar" Consumer
