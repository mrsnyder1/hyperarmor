#!/bin/bash
# Texture, model, export and item files of the quartz knight. "icons" as argument also renders the item icons again; SKIPTEX=1 leaves the texture alone.
P="/path/to/minecraft-armor"; cd "$P/scripts"; set -e
[ "$SKIPTEX" ] || { mkdir -p ../build/tex_quartz; py -3.10 bake_quartz.py ../build/tex_quartz; cp ../build/tex_quartz/*.png ../build/tex/; }
py -3.10 quartz.py ../build/quartz.pkl; py -3.10 export_armor.py ../build/quartz.pkl ../mod/src/main/resources/assets/hyperarmor quartz
if [ "$1" = icons ]; then
  export ALPHA=1 SIZE=512x512 SAMPLES=48
  ic() { ONLY=$1 "/path/to/minecraft-car/tools/blender/blender-5.3.1-windows-x64/blender.exe" -b -P preview.py -- ../build/quartz.pkl "$P/build/icon_" "$2" > ../build/icon_q${1%%,*}.log 2>&1; }
  ic head,headc quartz_helm:-.85,1.85,2.4:0,1.69,.0:120 & ic body,bodyc,sode,sodex,arm,armc,fore,forec,open,openc quartz_cuirass:-.8,1.35,3.2:0,1.20,0:100 & ic kz0,kz1,kz2,kz3,kz4,kz5,leg,legc,tabard quartz_tassets:-.8,1.0,2.6:0,.58,0:95 & wait
  ic shin,shinc,foot,footc quartz_greaves:-1.0,.7,2.4:0,.33,.03:115 & ic qsword quartz_sword:-3.8,.0,.45:0,.0,.45:92 & wait
fi
py -3.10 make_resources.py ../mod/src/main/resources
