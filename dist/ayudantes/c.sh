cd /mnt/games/Codex/2026-11-10/Claude/launcher-celular; S=/tmp/claude-1000/s/754370756984/scratchpad
export ANDROID_HOME=~/.local/opt/android-sdk JAVA_HOME=$(ls -d ~/.local/opt/jdk-17*)
nice -n 15 ./gradlew :app:compileDebugKotlin --max-workers=2 > $S/c.log 2>&1; grep -E '^e:|FAILED|BUILD|went wrong' -A1 $S/c.log | sed 's#file:///.*/java/##' | cut -c1-230 | head -${1:-60}
