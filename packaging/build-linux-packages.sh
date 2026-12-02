#!/usr/bin/env bash
# Build .deb (Debian/Ubuntu/Mint), .rpm (Fedora/openSUSE) and .pkg.tar.zst (Arch) packages
# from the PyInstaller app folder.
#
#   packaging/build-linux-packages.sh VERSION APP_DIR ICONS_DIR OUT_DIR
#
# APP_DIR is dist/HamRadioBanner; ICONS_DIR is the output of tools/make_icons.py.
# Needs fpm (gem install fpm), plus rpm, zstd and bsdtar (libarchive-tools) for the rpm/Arch packages.
set -euo pipefail
VERSION="$1"; APP_DIR="$2"; ICONS_DIR="$3"; OUT_DIR="$4"
HERE="$(cd "$(dirname "$0")" && pwd)"
REPO="$(cd "$HERE/.." && pwd)"
FPM="${FPM:-fpm}"

STAGE="$(mktemp -d)"; SCRIPTS="$(mktemp -d)"
trap 'rm -rf "$STAGE" "$SCRIPTS"' EXIT
mkdir -p "$STAGE/opt/hamradiobanner" "$STAGE/usr/bin" "$STAGE/usr/share/applications" \
         "$STAGE/usr/share/doc/hamradiobanner"
cp -a "$APP_DIR/." "$STAGE/opt/hamradiobanner/"
ln -s /opt/hamradiobanner/HamRadioBanner "$STAGE/usr/bin/hamradiobanner"
mkdir -p "$STAGE/usr/share/icons"
cp -a "$ICONS_DIR/hicolor" "$STAGE/usr/share/icons/"
cat > "$STAGE/usr/share/applications/hamradiobanner.desktop" <<DESKTOP
[Desktop Entry]
Type=Application
Name=Ham Radio Banner
Comment=Callsign, UTC/local time, weather, propagation and news banner
Exec=hamradiobanner
Icon=hamradiobanner
Terminal=false
Categories=Utility;HamRadio;
StartupWMClass=HamRadioBanner
DESKTOP
cp "$REPO/README.md" "$REPO/LICENSE" "$REPO/config.example.ini" "$STAGE/usr/share/doc/hamradiobanner/"

# Refresh the menu and icon caches after installing/removing (harmless if the tools are missing).
cat > "$SCRIPTS/postinst.sh" <<'SCRIPT'
#!/bin/sh
command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database -q /usr/share/applications || true
command -v gtk-update-icon-cache >/dev/null 2>&1 && gtk-update-icon-cache -q -t /usr/share/icons/hicolor || true
exit 0
SCRIPT
POST="$SCRIPTS/postinst.sh"

mkdir -p "$OUT_DIR"
common=(-s dir -n hamradiobanner --license MIT --vendor KD2YFY --maintainer "KD2YFY"
        --url "https://github.com/KD2YFY/HamRadioBanner"
        --description "Always-on-top shack banner: callsign, UTC/local clocks, weather, solar/band conditions and ham radio news"
        --after-install "$POST" --after-remove "$POST" -C "$STAGE" --force)

# Package versions can't contain "-" (used by test builds like 1.7.3-beta.1).
DEB_VER="${VERSION//-/\~}"; ARCH_VER="${VERSION//-/_}"

"$FPM" "${common[@]}" -t deb -v "$DEB_VER" --iteration 1 -a amd64 \
    -d "libegl1" -d "libgl1" -d "libfontconfig1" \
    -p "$OUT_DIR/hamradiobanner_${VERSION}_amd64.deb" opt usr
"$FPM" "${common[@]}" -t rpm -v "$DEB_VER" --iteration 1 -a x86_64 --rpm-os linux \
    -d "libglvnd-egl" -d "libglvnd-glx" -d "fontconfig" \
    -p "$OUT_DIR/hamradiobanner-${VERSION}-1.x86_64.rpm" opt usr
"$FPM" "${common[@]}" -t pacman -v "$ARCH_VER" --iteration 1 -a x86_64 \
    -d "libglvnd" -d "fontconfig" \
    -p "$OUT_DIR/hamradiobanner-${VERSION}-1-x86_64.pkg.tar.zst" opt usr
ls -la "$OUT_DIR"
