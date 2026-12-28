# Gradle con carga baja, para que el PC no se reinicie: 4 núcleos y un solo proceso a la vez.
cd /mnt/games/Codex/2026-11-10/Claude/launcher-celular
export ANDROID_HOME=~/.local/opt/android-sdk JAVA_HOME=$(ls -d ~/.local/opt/jdk-17*)
exec nice -n 15 taskset -c 0-3 ./gradlew --max-workers=1 --console=plain "$@"
