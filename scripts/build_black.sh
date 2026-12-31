#!/bin/bash
# Textures, model, export and item files of the black knight. "icons" as argument also renders the item icons again; SKIPTEX=1 leaves the textures (35 s) alone.
P="/path/to/minecraft-armor"; cd "$P/scripts"; set -e
[ "$SKIPTEX" ] || { mkdir -p ../build/tex_black; py -3.10 bake_black.py ../build/tex_black; cp ../build/tex_black/*.png ../build/tex/; }
py -3.10 black.py ../build/black.pkl; py -3.10 export_armor.py ../build/black.pkl ../mod/src/main/resources/assets/hyperarmor black
if [ "$1" = icons ]; then
  export ALPHA=1 SIZE=512x512 SAMPLES=48
  ic() { ONLY=$1 "/path/to/minecraft-car/tools/blender/blender-5.3.1-windows-x64/blender.exe" -b -P preview.py -- ../build/black.pkl "$P/build/icon_" "$2" > ../build/icon_b${1%%,*}.log 2>&1; }
  ic head,headc dread_helm:-.75,1.85,2.4:0,1.64,.0:150 & ic body,bodyc,sode,arm,armc,fore,forec,open,openc dread_cuirass:-.8,1.35,3.2:0,1.17,0:112 & ic kz0,kz1,kz2,kz3,kz4,kz5,leg,legc,tabard dread_tassets:-.8,1.0,2.6:0,.58,0:95 & wait
  ic shin,shinc,foot,footc dread_greaves:-1.0,.7,2.4:0,.30,.03:120 & ic blacksword dread_longsword:-3.8,.0,.45:0,.0,.45:92 & wait
fi
py -3.10 make_resources.py ../mod/src/main/resources
