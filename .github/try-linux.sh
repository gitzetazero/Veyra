#!/bin/bash
# SPDX-License-Identifier: GPL-3.0-only
# Installs Veyra in a clean copy of a Linux distribution, as people do there, and opens it, its AppImage and Minecraft.
# `packages.yml` runs it as root in a container, with the packages in `out` and the launcher's tests in `tests`.
set -euxo pipefail
. /etc/os-release

# The package first and alone, so that nothing it needs is already there for another reason. Then a screen without a
# monitor, and what draws on it without a graphics card.
case " $ID ${ID_LIKE-} " in
  *arch* | *manjaro*)
    # The keys in an old image do not know who signs the packages of today.
    if [ "$ID" = manjaro ]; then pacman -Sy --noconfirm archlinux-keyring manjaro-keyring; fi
    pacman -Syu --noconfirm
    pacman -U --noconfirm out/Veyra.pkg.tar.zst
    # As an update does.
    pacman -U --noconfirm out/Veyra.pkg.tar.zst
    pacman -S --noconfirm --needed xorg-server-xvfb mesa vulkan-swrast procps-ng
    # The launcher has to know that this is how it was installed, to update itself.
    grep -q __TAURI_BUNDLE_TYPE_VAR_PAC /usr/bin/veyra-launcher
    ;;
  *suse*)
    zypper --non-interactive refresh
    zypper --non-interactive install --allow-unsigned-rpm out/Veyra.rpm
    zypper --non-interactive install xorg-x11-server-Xvfb dbus-1-daemon dbus-1-tools Mesa-dri Mesa-libGL1 Mesa-libEGL1 procps
    ;;
  *fedora*)
    dnf install -y out/Veyra.rpm
    dnf install -y xorg-x11-server-Xvfb /usr/bin/dbus-run-session mesa-dri-drivers mesa-libGL mesa-libEGL procps-ng
    ;;
  *debian* | *ubuntu*)
    export DEBIAN_FRONTEND=noninteractive
    apt-get update
    apt-get install -y ./out/Veyra.deb
    apt-get install -y xvfb dbus libgl1-mesa-dri libglx-mesa0 libegl1 procps
    ;;
  *) exit 1 ;;
esac

# What Minecraft before 1.13 needs has to come with the package.
command -v xrandr
useradd --create-home player
chmod +x out/Veyra.AppImage tests/core
mkdir -p shots /tmp/screen
Xvfb :9 -screen 0 1280x800x24 -fbdir /tmp/screen &
sleep 3
player() {
  runuser -u player -- env HOME=/home/player DISPLAY=:9 APPIMAGE_EXTRACT_AND_RUN=1 SDL_VIDEO_FORCE_EGL=1 "$@"
}

# Opens a launcher, and checks that it is still open and has started to install VEYRA.
open() {
  local name=$1 home=/home/player/$1
  player VEYRA_HOME="$home" dbus-run-session -- "$2" &
  local pid=$!
  sleep 30
  cp /tmp/screen/Xvfb_screen0 "shots/$name.xwd"
  kill -0 $pid
  test -s "$home/shared/versions/list.json"
  pkill -KILL -u player || true
  wait $pid || true
  rm -rf "$home"
}
open package /usr/bin/veyra-launcher
open appimage "$PWD/out/Veyra.AppImage"

# The oldest way of opening a window that Minecraft has, and the newest, with VEYRA's mods.
cd /home/player
for game in 1_12 veyra; do
  player "$OLDPWD/tests/core" "opens_$game" --ignored --nocapture
done
