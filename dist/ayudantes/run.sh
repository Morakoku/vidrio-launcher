cd /mnt/games/Codex/2026-11-10/Claude/launcher-celular; S=/tmp/claude-1000/s/754370756984/scratchpad
export ANDROID_HOME=~/.local/opt/android-sdk JAVA_HOME=$(ls -d ~/.local/opt/jdk-17*)
nice -n 15 ./gradlew :app:testDebugUnitTest --max-workers=2 > $S/t.log 2>&1; grep -E '^e:|FAILED|BUILD' $S/t.log | sed 's#file:///.*/vidrio/##' | head -30
grep -ho '<testsuite [^>]*errors="[0-9]*"' app/build/test-results/testDebugUnitTest/*.xml; grep -h -A1 '<failure' app/build/test-results/testDebugUnitTest/*.xml | cut -c1-330 | head -30
