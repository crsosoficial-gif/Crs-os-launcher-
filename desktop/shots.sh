#!/bin/bash
# Arranca la ISO en QEMU y guarda capturas en ./shots
set -eu
mkdir -p shots
qemu-system-x86_64 -enable-kvm -cpu host -m 6144 -smp 4 -vga std -display none \
  -cdrom crs-os.iso -boot d -monitor unix:/tmp/mon,server,nowait -daemonize
mon() { echo "$1" | socat - UNIX-CONNECT:/tmp/mon >/dev/null; sleep 1; }
shot() { mon "screendump $PWD/shots/$1.ppm"; sleep 2; convert shots/$1.ppm shots/$1.png; rm shots/$1.ppm; }
sleep 20; shot 1-arranque; mon "sendkey ret"
sleep 150; shot 2-escritorio
sleep 90; shot 3-escritorio
mon "sendkey meta_l"; sleep 15; shot 4-menu
mon quit
