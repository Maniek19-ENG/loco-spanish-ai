set -e
B=sdk/build-tools/36.0.0; J=lib/dexlib2.jar:lib/util.jar:lib/guava-33.4.0-jre.jar; CPB=lib/gson-2.14.0.jar:lib/okhttp-jvm-5.5.0.jar:lib/kotlinx-coroutines-core-jvm-1.11.0.jar:lib/okio.jar
javac -cp $J -d tool tool/*.java 2>&1 | grep -v Picked || true
rm -rf mine d8out outdex; mkdir -p mine d8out outdex
(cd out/app; find com -name '*.class' | grep -E 'personality/|realtime/(SpokenRoastPolicy|GeminiPreview|GeminiProtocol|GeminiLiveClient)[.$]|tutor/(TopicLessons|Lesson|LessonBoard|Board|BoardWord)[.$]|voice/(EchoGate|SpanishSpeech|PatternVoice)|ui/(.*LiveUiKt|.*UltronOrbKt|OrbModel)' | xargs -d'\n' cp --parents -t ../../mine)
$B/d8 --release --min-api 26 --lib sdk/platforms/android-36/android.jar $(for c in kotlinc/lib/kotlin-stdlib.jar ${CPB//:/ } cmp/*.jar out/app; do echo --classpath $c; done) --output d8out $(find mine -name '*.class') >d8.log 2>&1 || { grep -i error d8.log | head; exit 1; }
java -Dfile.encoding=UTF-8 -cp $J:tool Merge apk/classes2.dex d8out/classes.dex outdex new/teksty-ekranow.tsv 2>&1 | grep -E 'kolory|strings|MISS|Exception|at ' ; java -cp $J:tool Check apk/classes.dex outdex/classes2.dex apk/classes3.dex outdex/classes4.dex 2>&1 | grep -v Picked
python3 tool/axml.py; python3 tool/obok.py; python3 tool/pack.py; $B/zipalign -f -P 16 4 unsigned.apk aligned.apk
$B/apksigner sign --ks loco-klucz.keystore --ks-pass env:LOCO_KS_PASS --out LOCO.apk aligned.apk 2>/dev/null; $B/apksigner verify LOCO.apk 2>/dev/null && $B/aapt2 dump badging LOCO.apk 2>/dev/null | head -1 | cut -c1-90
