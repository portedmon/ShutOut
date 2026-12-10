#!/bin/bash
# このファイルをダブルクリックすると、この Mac 用に ShutOut をビルドして Safari に追加する。
source "$(dirname "$0")/scripts/common.sh"
clear
bold "ShutOut · install on this Mac"
echo

check_xcode
ensure_project
find_team optional

bold "Building ShutOut for Mac…"
if [ -n "$TEAM_ID" ]; then
  SIGNING=(-allowProvisioningUpdates DEVELOPMENT_TEAM="$TEAM_ID")
else
  # Xcode に Apple ID がない場合：この Mac 専用の署名にする。その場合 Safari で
  #「未署名の拡張機能を許可」をオンにする必要がある（下記参照）。
  SIGNING=(CODE_SIGN_IDENTITY=- CODE_SIGN_STYLE=Manual DEVELOPMENT_TEAM= PROVISIONING_PROFILE_SPECIFIER=)
fi
if ! run_build mac-build \
  -scheme ShutOut-macOS -configuration Release \
  -destination "platform=macOS" \
  BUNDLE_ID_PREFIX="$BUNDLE_ID_PREFIX" "${SIGNING[@]}" \
  build; then
  fail "The build didn't work." "The full log is in apple/build/mac-build.log."
fi
ok "Built"

# アプリケーションフォルダへコピーする（書き込めれば全ユーザー共通の方）。
DEST_DIR="/Applications"
[ -w "$DEST_DIR" ] || DEST_DIR="$HOME/Applications"
mkdir -p "$DEST_DIR"
DEST="$DEST_DIR/ShutOut.app"
osascript -e 'quit app "ShutOut"' >/dev/null 2>&1 || true
rm -rf "$DEST"
ditto "$BUILD_DIR/DerivedData/Build/Products/Release/ShutOut.app" "$DEST" || fail "Couldn't copy ShutOut to $DEST_DIR."
ok "Installed to $DEST"

# アプリを一度開くと拡張機能が Safari に登録される。
open "$DEST"

echo
bold "Done! Now switch the extension on:"
info "1. Safari › Settings… › Extensions › tick ShutOut."
info "2. Click “Edit Websites…” and allow youtube.com, instagram.com and x.com."
info "3. Click the ShutOut button in Safari's toolbar to set your limits."
if [ -z "$TEAM_ID" ]; then
  echo
  warn "ShutOut was signed for this Mac only, so Safari hides it until you allow that:"
  info "Safari › Settings… › Advanced › tick “Show features for web developers”,"
  info "then Safari › Settings… › Developer › tick “Allow unsigned extensions”."
  info "(Safari turns this off each time it quits. Adding your Apple ID in Xcode › Settings ›"
  info " Accounts and running this again avoids that.)"
fi
echo
read -r -p "Press Return to close this window." _ || true
