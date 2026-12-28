cd /mnt/games/Codex/2026-11-10/Claude/launcher-celular; S=/tmp/claude-1000/s/754370756984/scratchpad
export ANDROID_HOME=~/.local/opt/android-sdk JAVA_HOME=$(ls -d ~/.local/opt/jdk-17*)
a=(); for t in "$@"; do a+=(--tests "$t"); done
nice -n 15 ./gradlew :app:testDebugUnitTest "${a[@]}" --max-workers=2 > $S/t.log 2>&1; grep -E '^e:|FAILED|BUILD' $S/t.log | sed 's#file:///.*/java/##' | cut -c1-250 | head -30
grep -h -A2 '<failure' app/build/test-results/testDebugUnitTest/*.xml | cut -c1-500 | head -30
