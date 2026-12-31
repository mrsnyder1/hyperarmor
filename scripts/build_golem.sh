#!/bin/bash
# Texture, model, export and item files of the golem. "icons" as argument also renders the item icons again; SKIPTEX=1 leaves the textures alone.
P="/path/to/minecraft-armor"; cd "$P/scripts"; export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1; set -e
[ "$SKIPTEX" ] || { mkdir -p ../build/tex_golem; py -3.10 bake_golem.py ../build/tex_golem; cp ../build/tex_golem/*.png ../build/tex/; }
py -3.10 golem.py ../build/golem.pkl; py -3.10 export_armor.py ../build/golem.pkl ../mod/src/main/resources/assets/hyperarmor golem
if [ "$1" = icons ]; then
  export ALPHA=1 SIZE=512x512 SAMPLES=48
  ic() { ONLY=$1 "/path/to/minecraft-car/tools/blender/blender-5.3.1-windows-x64/blender.exe" -b -P preview.py -- ../build/golem.pkl "$P/build/icon_" "$2" > ../build/icon_g${1%%,*}.log 2>&1; }
  ic head,headc golem_helm:-.85,1.85,2.4:0,1.655,.0:125 & ic body,bodyc,sode,sodex,sodey,forex,forey,arm,armc,fore,forec,open,openc golem_cuirass:-.8,1.35,3.2:0,1.20,0:90 & ic hips,leg,legx,legy,legc golem_tassets:-.8,1.0,2.6:0,.73,0:110 & wait
  ic shin,shinc,shinx,shiny,foot,footc,footx,footy golem_greaves:-1.0,.7,2.4:0,.29,.03:112 & wait
fi
py -3.10 make_resources.py ../mod/src/main/resources
