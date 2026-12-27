# Source this: start [mode], c "/command", D (drive.sh), stopc. Starts the client in the test world with cheats.
D=tools/testworld/drive.sh
c(){ $D key t; sleep 0.6; $D type "$1"; sleep 0.3; $D key Return; sleep 0.7; }
start(){ (setsid nohup tools/testworld/live_client.sh ${1:-garage} >/tmp/lc.log 2>&1 &); sleep 12
  for i in $(seq 1 120); do grep -q "joined the game" /tmp/golemgarage/client_run.log 2>/dev/null && break; sleep 2; done
  sleep 9; $D key Escape; $D click 319 101; c '/datapack disable "file/golemtest"'; c "/function gtest:clear"; }
stopc(){ tools/testworld/live_client.sh stop; sleep 3; }
errs(){ grep -E "Exception|Missing|missing|Unable to load|ERROR" /tmp/golemgarage/client_run.log | grep -v "OpenAL\|SoundEngine\|narrator\|ALSA" | sort | uniq -c | head -${1:-15} | cut -c1-260; }
# view "<selector>" UP BACK: stand on an invisible block above and behind something and look down at it, then: shot NAME.
view(){ c "/execute at $1 run setblock ~ ~$(($2-1)) ~$3 barrier"; c "/execute at $1 run tp @p ~ ~$2 ~$3 180 ${4:-35}"; sleep 2; }
shot(){ $D key F1; sleep 0.4; $D shot $1; $D key F1; }
sheet(){ (cd /tmp/golemgarage; o=$1; shift; montage $(printf '%s.png ' "$@") -resize 640x -tile 2x -geometry +4+4 $o.png); }
