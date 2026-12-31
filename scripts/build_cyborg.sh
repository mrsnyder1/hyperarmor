#!/bin/bash
# Texture, model, export and item files of the cyborg. "icons" as argument also renders the item icons again; SKIPTEX=1 leaves the textures alone.
P="/path/to/minecraft-armor"; cd "$P/scripts"; set -e
[ "$SKIPTEX" ] || { mkdir -p ../build/tex_cyborg; py -3.10 bake_cyborg.py ../build/tex_cyborg; cp ../build/tex_cyborg/*.png ../build/tex/; }
py -3.10 cyborg.py ../build/cyborg.pkl; py -3.10 export_armor.py ../build/cyborg.pkl ../mod/src/main/resources/assets/hyperarmor cyborg
if [ "$1" = icons ]; then
  export ALPHA=1 SIZE=512x512 SAMPLES=48
  ic() { ONLY=$1 "/path/to/minecraft-car/tools/blender/blender-5.3.1-windows-x64/blender.exe" -b -P preview.py -- ../build/cyborg.pkl "$P/build/icon_" "$2" > ../build/icon_c${1%%,*}.log 2>&1; }
  ic head,headc cyber_helm:-.85,1.85,2.4:0,1.655,.0:125 & ic body,bodyc,sode,arm,armc,fore,forec,open,openc cyber_cuirass:-.8,1.35,3.2:0,1.20,0:90 & ic hips,leg,legc cyber_tassets:-.8,1.0,2.6:0,.73,0:110 & wait
  ic shin,shinc,foot,footc cyber_greaves:-1.0,.7,2.4:0,.29,.03:112 & ic cykatana cyber_katana:-3.8,.0,.36:0,.0,.36:92 & wait
fi
py -3.10 make_resources.py ../mod/src/main/resources
