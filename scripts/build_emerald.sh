#!/bin/bash
# Textures, model, export and item files of the emerald knight. "icons" as argument also renders the item icons again; SKIPTEX=1 leaves the textures (35 s) alone.
P="/path/to/minecraft-armor"; cd "$P/scripts"; set -e
[ "$SKIPTEX" ] || { mkdir -p ../build/tex_emerald; py -3.10 bake_emerald.py ../build/tex_emerald; cp ../build/tex_emerald/*.png ../build/tex/; }
py -3.10 emerald.py ../build/emerald.pkl; py -3.10 export_armor.py ../build/emerald.pkl ../mod/src/main/resources/assets/hyperarmor emerald
if [ "$1" = icons ]; then
  export ALPHA=1 SIZE=512x512 SAMPLES=48
  ic() { ONLY=$1 "/path/to/minecraft-car/tools/blender/blender-5.3.1-windows-x64/blender.exe" -b -P preview.py -- ../build/emerald.pkl "$P/build/icon_" "$2" > ../build/icon_e${1%%,*}.log 2>&1; }
  ic head,headc emerald_helm:-.75,1.85,2.4:0,1.64,.0:150 & ic body,bodyc,sode,arm,armc,fore,forec,open,openc emerald_cuirass:-.8,1.35,3.2:0,1.17,0:112 & ic kz0,kz1,kz2,kz3,kz4,kz5,leg,legc,tabard emerald_tassets:-.8,1.0,2.6:0,.58,0:95 & wait
  ic shin,shinc,foot,footc emerald_greaves:-1.0,.7,2.4:0,.30,.03:120 & ic emsword emerald_sword:-3.8,.0,.45:0,.0,.45:92 & ic emshield emerald_shield:-.55,.1,2.2:0,-.13,0:72 & wait
fi
py -3.10 make_resources.py ../mod/src/main/resources
