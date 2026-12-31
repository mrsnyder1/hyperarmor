#!/bin/bash
# Textures, model, export and item files of the gilded paladin (about 20 s). "icons" as argument also renders the item icons again.
P="/path/to/minecraft-armor"; cd "$P/scripts"; set -e
[ "$SKIPTEX" ] || { mkdir -p ../build/tex_new; py -3.10 bake_gold.py ../build/tex_new; cp ../build/tex_new/{oldgold,oldgold_pbr,oldgold_dark,oldgold_dark_pbr,strap,strap_pbr,burlap,burlap_pbr}.png ../build/tex/; }
py -3.10 gold.py ../build/gold.pkl; py -3.10 export_armor.py ../build/gold.pkl ../mod/src/main/resources/assets/hyperarmor gold
if [ "$1" = icons ]; then
  export ALPHA=1 SIZE=512x512 SAMPLES=48
  ic() { ONLY=$1 "/path/to/minecraft-car/tools/blender/blender-5.3.1-windows-x64/blender.exe" -b -P preview.py -- ../build/gold.pkl "$P/build/icon_" "$2" > ../build/icon_g${1%%,*}.log 2>&1; }
  ic head,headc gilded_winged_helm:-.75,1.85,2.4:0,1.78,.0:112 & ic body,bodyc,sode,arm,armc,fore,forec,open,openc gilded_cuirass:-.8,1.35,3.2:0,1.17,0:112 & ic kz0,kz1,kz2,kz3,kz4,kz5,leg,legc gilded_tassets:-.8,1.1,2.6:0,.70,0:125 & wait
  ic shin,shinc,foot,footc gilded_greaves:-1.0,.7,2.4:0,.30,.03:120 & ic longsword gilded_longsword:-3.8,.0,.42:0,.0,.42:100 & wait
fi
py -3.10 make_resources.py ../mod/src/main/resources
