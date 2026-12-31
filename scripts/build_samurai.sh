#!/bin/bash
# Textures, model, export and item files of the samurai suit (about half a minute). "icons" as argument also renders the item icons again.
P="/path/to/minecraft-armor"; cd "$P/scripts"; set -e
[ -d ../build/tex ] && [ ../build/tex -nt bake_textures.py ] || py -3.10 bake_textures.py ../build/tex
py -3.10 samurai.py ../build/samurai.pkl; py -3.10 export_armor.py ../build/samurai.pkl ../mod/src/main/resources/assets/hyperarmor samurai
if [ "$1" = icons ]; then
  export ALPHA=1 SIZE=512x512 SAMPLES=64
  ic() { ONLY=$1 "/path/to/minecraft-car/tools/blender/blender-5.3.1-windows-x64/blender.exe" -b -P preview.py -- ../build/samurai.pkl "$P/build/icon_" "$2" > ../build/icon.log 2>&1; }
  ic head samurai_kabuto:.75,1.80,2.0:0,1.705,.03:135; HORNS=1 ic head,oxhorns samurai_horned_kabuto:.75,1.88,2.2:0,1.76,.03:125
  ic body,bodyc,sode,arm,armc,fore,forec,open,openc samurai_do:.8,1.35,3.2:0,1.17,0:118; ic kz0,kz1,kz2,kz3,kz4,kz5,kz6,leg,legc samurai_haidate:.8,1.1,2.6:0,.72,0:135
  ic shin,shinc,foot,footc samurai_suneate:1.0,.7,2.4:0,.29,.03:125; ic katana katana:-3.0,.35,.40:0,.0,.33:100
fi
py -3.10 make_resources.py ../mod/src/main/resources
