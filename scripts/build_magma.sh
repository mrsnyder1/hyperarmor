#!/bin/bash
# Texture, model, export and item files of the magma knight. "icons" as argument also renders the item icons again; SKIPTEX=1 leaves the textures alone.
P="/path/to/minecraft-armor"; cd "$P/scripts"; set -e
[ "$SKIPTEX" ] || { mkdir -p ../build/tex_magma; py -3.10 bake_magma.py ../build/tex_magma; cp ../build/tex_magma/*.png ../build/tex/; }
py -3.10 magma.py ../build/magma.pkl; py -3.10 export_armor.py ../build/magma.pkl ../mod/src/main/resources/assets/hyperarmor magma
if [ "$1" = icons ]; then
  export ALPHA=1 SIZE=512x512 SAMPLES=48
  ic() { ONLY=$1 "/path/to/minecraft-car/tools/blender/blender-5.3.1-windows-x64/blender.exe" -b -P preview.py -- ../build/magma.pkl "$P/build/icon_" "$2" > ../build/icon_m${1%%,*}.log 2>&1; }
  ic head,headc magma_helm:-.85,1.85,2.4:0,1.69,.0:120 & ic body,bodyc,sode,sodex,sodey,arm,armc,fore,forec,open,openc magma_cuirass:-.8,1.35,3.2:0,1.20,0:90 & ic kz0,kz1,kz2,kz3,kz4,kz5,leg,legc,tabard magma_tassets:-.8,1.0,2.6:0,.58,0:95 & wait
  ic shin,shinc,foot,footc magma_greaves:-1.0,.7,2.4:0,.33,.03:115 & ic magmasword magma_sword:-3.8,.0,.4:0,.0,.4:92 & wait
fi
py -3.10 make_resources.py ../mod/src/main/resources
