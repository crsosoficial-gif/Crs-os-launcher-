#!/bin/bash
# Genera la ISO de CRS OS. Ejecutar como root en Debian 13 (contenedor privilegiado).
set -euo pipefail
SRC="$(cd "$(dirname "$0")" && pwd)"
apt-get update
apt-get install -y live-build
mkdir -p /tmp/crs && cd /tmp/crs
lb config \
  --distribution trixie --architectures amd64 --binary-images iso-hybrid \
  --archive-areas "main contrib non-free-firmware" --debian-installer none \
  --iso-volume CRS_OS --image-name crs-os --chroot-squashfs-compression-type xz \
  --firmware-chroot false --firmware-binary false --apt-indices false --memtest none \
  --bootappend-live "boot=live components quiet splash locales=es_ES.UTF-8 keyboard-layouts=es timezone=Europe/Madrid hostname=crs-os username=crs user-fullname=CRS"

cat > config/package-lists/crs.list.chroot <<'LIST'
plasma-desktop plasma-workspace sddm sddm-theme-breeze systemsettings kscreen powerdevil
plasma-nm plasma-pa plasma-discover dolphin konsole kate ark gwenview okular kde-spectacle
firefox-esr firefox-esr-l10n-es-es network-manager pipewire-audio
firmware-amd-graphics firmware-intel-graphics firmware-misc-nonfree firmware-sof-signed locales
firmware-iwlwifi firmware-realtek firmware-atheros firmware-brcm80211 firmware-mediatek
calamares calamares-settings-debian
LIST

I=config/includes.chroot
LNF=$I/usr/share/plasma/look-and-feel/org.crsos.desktop
mkdir -p $LNF/contents/layouts $I/usr/share/wallpapers $I/usr/share/icons/hicolor/512x512/apps
cp "$SRC/layout.js" $LNF/contents/layouts/org.kde.plasma.desktop-layout.js
cp "$SRC/wallpaper.png" $I/usr/share/wallpapers/crsos.png
cp "$SRC/crs-os.png" $I/usr/share/icons/hicolor/512x512/apps/crs-os.png
cat > $LNF/metadata.json <<'JSON'
{ "KPackageStructure": "Plasma/LookAndFeel", "X-Plasma-APIVersion": "2",
  "KPlugin": { "Id": "org.crsos.desktop", "Name": "CRS OS", "Version": "1.0" } }
JSON

cat > config/hooks/normal/9000-crs.hook.chroot <<'HOOK'
#!/bin/sh
set -e
mkdir -p /etc/xdg
cp /usr/share/color-schemes/BreezeDark.colors /etc/xdg/kdeglobals
printf '\n[KDE]\nLookAndFeelPackage=org.crsos.desktop\nSingleClick=false\n' >> /etc/xdg/kdeglobals
sed -i 's/^PRETTY_NAME=.*/PRETTY_NAME="CRS OS 1.0"/' /usr/lib/os-release
gtk-update-icon-cache -f /usr/share/icons/hicolor || true
HOOK
chmod +x config/hooks/normal/9000-crs.hook.chroot

lb build
cp crs-os*.iso "$SRC/../crs-os-1.0.iso"
