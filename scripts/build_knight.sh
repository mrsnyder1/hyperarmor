#!/bin/bash
# Model, export and item files of the crystal knight (seconds). "icons" as argument also renders the item icons again.
P="/path/to/minecraft-armor"; cd "$P/scripts"; set -e
py -3.10 knight.py ../build/knight.pkl; py -3.10 export_armor.py ../build/knight.pkl ../mod/src/main/resources/assets/hyperarmor knight
if [ "$1" = icons ]; then
  export ALPHA=1 SIZE=512x512 SAMPLES=64
  ic() { ONLY=$1 "/path/to/minecraft-car/tools/blender/blender-5.3.1-windows-x64/blender.exe" -b -P preview.py -- ../build/knight.pkl "$P/build/icon_" "$2" > ../build/icon_${1%%,*}.log 2>&1; }
  ic head,headc crystal_crown_helm:.75,1.85,2.4:0,1.775,.0:112 & ic body,bodyc,sode,arm,armc,fore,forec,open,openc crystal_cuirass:.8,1.35,3.2:0,1.17,0:112 &
  ic kz0,kz1,kz2,kz3,kz4,kz5,leg,legc crystal_tassets:.8,1.1,2.6:0,.70,0:125 & wait
  ic shin,shinc,foot,footc crystal_greaves:1.0,.7,2.4:0,.30,.03:120 & ic greatsword crystal_greatsword:-4.2,.0,.45:0,.0,.45:92 & wait
fi
py -3.10 make_resources.py ../mod/src/main/resources
