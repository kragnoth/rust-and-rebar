#!/usr/bin/env bash
# Pictures of the pipes, pumps and encased parts from a hidden client. Usage: tools/visual_test.sh [create|slagworks] [gradle options]
# Needs kwin_wayland. Pictures and log: run/shots-<which>.
set -u
cd "$(dirname "$0")/.."
which="${1:-create}"
shift
dir="run/shots-$which"
mkdir -p "$dir"
cat > "$dir/options.txt" <<EOT
onboardAccessibility:false
skipMultiplayerWarning:true
tutorialStep:none
renderDistance:4
maxFps:30
overrideWidth:1280
overrideHeight:720
enableVsync:false
soundCategory_master:0.0
narrator:0
inactivityFpsLimit:"minimized"
EOT
cat > "$dir/run.sh" <<EOT
#!/usr/bin/env bash
exec ./gradlew runShots -Pindustry=$which --console=plain $*
EOT
chmod +x "$dir/run.sh"
timeout "${VISUAL_TEST_TIMEOUT:-240}" dbus-run-session kwin_wayland --virtual --width 1280 --height 720 --no-lockscreen --xwayland \
    -s "wayland-rustandrebar-$$" --exit-with-session "$PWD/$dir/run.sh" > "$dir/run.log" 2>&1
grep -E "SHOTS" "$dir/logs/latest.log" | cut -c1-200
