#!/bin/bash
# このファイルをダブルクリックすると、ShutOut をビルドしてこの Mac に接続した iPhone に入れる。
source "$(dirname "$0")/scripts/common.sh"
clear
bold "ShutOut · install on iPhone"
echo

check_xcode
ensure_platform
ensure_project
find_team required

# ---- iPhone を探す ----

list_iphones() {
  local json="$BUILD_DIR/devices.json"
  mkdir -p "$BUILD_DIR"
  xcrun devicectl list devices --json-output "$json" >/dev/null 2>&1 || return 0
  /usr/bin/python3 -I - "$json" <<'PY'
import json, sys
try:
    data = json.load(open(sys.argv[1]))
except Exception:
    sys.exit(0)
for d in data.get("result", {}).get("devices", []):
    hw = d.get("hardwareProperties", {})
    # 実機の iPhone / iPad のみ（シミュレータは除外）。
    if hw.get("platform") != "iOS" or hw.get("reality", "physical") != "physical":
        continue
    conn = d.get("connectionProperties", {})
    props = d.get("deviceProperties", {})
    print("|".join([
        hw.get("udid", ""),
        props.get("name", hw.get("marketingName", "iPhone")),
        conn.get("pairingState", ""),
        props.get("developerModeStatus", ""),
        conn.get("tunnelState", ""),
    ]))
PY
}

bold "Looking for your iPhone…"
while true; do
  DEVICE_LINE="$(list_iphones | awk -F'|' '$5 != "unavailable"' | head -1)"
  if [ -z "$DEVICE_LINE" ]; then
    warn "No iPhone found."
    info "• Plug your iPhone into this Mac with a USB cable."
    info "• Unlock it. If it asks “Trust This Computer?”, tap Trust and enter your passcode."
    pause_for "Connect and unlock your iPhone."
    continue
  fi
  IFS='|' read -r UDID NAME PAIRING DEVMODE _TUNNEL <<<"$DEVICE_LINE"
  if [ "$PAIRING" != "paired" ]; then
    warn "$NAME hasn't trusted this Mac yet."
    info "Unlock it and tap Trust when it asks, then enter your passcode."
    pause_for "Trust this Mac on your iPhone."
    continue
  fi
  if [ "$DEVMODE" = "disabled" ]; then
    warn "Developer Mode is off on $NAME. It's needed to install apps from your own Mac."
    info "On the iPhone: Settings › Privacy & Security › Developer Mode › turn it on."
    info "The iPhone restarts; after it does, unlock it and tap Turn On."
    pause_for "Turn on Developer Mode."
    continue
  fi
  break
done
ok "Found $NAME"

# ---- ビルド ----

bold "Building ShutOut for $NAME (the first build takes a few minutes)…"
if ! run_build iphone-build \
  -scheme ShutOut-iOS -configuration Release \
  -destination "id=$UDID" \
  -allowProvisioningUpdates -allowProvisioningDeviceRegistration \
  DEVELOPMENT_TEAM="$TEAM_ID" BUNDLE_ID_PREFIX="$BUNDLE_ID_PREFIX" \
  build; then
  fail "The build didn't work." \
    "The full log is in apple/build/iphone-build.log." \
    "If it mentions your account or a provisioning profile: open Xcode › Settings › Accounts," \
    "check you're signed in, then run this again."
fi
APP="$BUILD_DIR/DerivedData/Build/Products/Release-iphoneos/ShutOut.app"
ok "Built"

# SHUTOUT_BUILD_ONLY=1 のときはビルドと署名の確認だけ行い、iPhone へはインストールしない
if [ "${SHUTOUT_BUILD_ONLY:-0}" = "1" ]; then
  echo
  bold "Build only: ShutOut was built and signed for $NAME but not installed."
  info "App: $APP"
  exit 0
fi

# ---- インストール ----

bold "Installing on $NAME…"
if ! xcrun devicectl device install app --device "$UDID" "$APP" >"$BUILD_DIR/install.log" 2>&1; then
  grep -iE "error|fail" "$BUILD_DIR/install.log" | head -8
  fail "Couldn't install on $NAME." "Keep the iPhone unlocked and plugged in, then run this again." \
    "The full log is in apple/build/install.log."
fi
ok "Installed"

if ! xcrun devicectl device process launch --device "$UDID" "$BUNDLE_ID_PREFIX" >/dev/null 2>&1; then
  echo
  warn "One more step on the iPhone, because the app is signed with your own Apple ID:"
  info "Settings › General › VPN & Device Management › your Apple ID › Trust."
fi

echo
bold "Done! Now switch the extension on:"
info "1. iPhone Settings › Apps › Safari › Extensions › ShutOut › turn it on."
info "2. Under Permissions, allow youtube.com, instagram.com and x.com (or All Websites)."
info "3. In Safari, tap the page menu at the left of the address bar › ShutOut to set limits."
echo
warn "With a free Apple ID, apps you install yourself stop opening after 7 days."
info "When that happens, plug in and double-click this file again. Your limits are kept."
echo
read -r -p "Press Return to close this window." _ || true
