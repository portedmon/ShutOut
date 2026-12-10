#!/bin/bash
#「Install on iPhone.command」と「Install on Mac.command」の共通処理。
# この Mac の Xcode で ShutOut をビルドする。どこにもアップロードはしない。

set -uo pipefail

APPLE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PROJECT="$APPLE_DIR/ShutOut.xcodeproj"
BUILD_DIR="$APPLE_DIR/build"
TEAM_FILE="$APPLE_DIR/.team-id"
XCODE_APP="${XCODE_APP:-/Applications/Xcode.app}"

bold() { printf '\033[1m%s\033[0m\n' "$*"; }
info() { printf '  %s\n' "$*"; }
ok() { printf '\033[32m✓\033[0m %s\n' "$*"; }
warn() { printf '\033[33m!\033[0m %s\n' "$*"; }

fail() {
  printf '\n\033[31m✗ %s\033[0m\n' "$1"
  shift
  for line in "$@"; do info "$line"; done
  echo
  read -r -p "Press Return to close this window." _ || true
  exit 1
}

pause_for() {
  echo
  read -r -p "$1 Then press Return to continue (or close this window to stop)." _ || exit 1
}

# ---- Xcode ----

check_xcode() {
  bold "Checking Xcode…"
  if [ ! -d "$XCODE_APP" ]; then
    fail "Xcode isn't installed." \
      "Install Xcode from the Mac App Store (it's free), open it once, then run this again."
  fi
  export DEVELOPER_DIR="$XCODE_APP/Contents/Developer"

  if ! xcodebuild -license check >/dev/null 2>&1; then
    warn "Xcode's license hasn't been accepted yet."
    info "Your Mac password is needed once to accept it."
    sudo xcodebuild -license accept || fail "Couldn't accept the Xcode license." \
      "Open Xcode once and agree to the license, then run this again."
  fi
  if ! xcodebuild -checkFirstLaunchStatus >/dev/null 2>&1; then
    info "Finishing Xcode's first-time setup…"
    xcodebuild -runFirstLaunch >/dev/null 2>&1 || true
  fi
  ok "Xcode $(xcodebuild -version 2>/dev/null | head -1 | awk '{print $2}')"
}

ensure_platform() { # $1 = iOS
  if ! xcodebuild -showsdks 2>/dev/null | grep -q "iphoneos"; then
    bold "Downloading Xcode's iPhone support (one time, a few GB)…"
    xcodebuild -downloadPlatform iOS || fail "Couldn't download iPhone support for Xcode." \
      "Open Xcode › Settings › Components and install iOS, then run this again."
  fi
}

# ---- プロジェクト ----

ensure_project() {
  if [ -d "$PROJECT" ]; then
    return
  fi
  bold "Generating the Xcode project…"
  if ! command -v xcodegen >/dev/null 2>&1; then
    if command -v brew >/dev/null 2>&1; then
      brew install xcodegen || fail "Couldn't install XcodeGen."
    else
      fail "ShutOut.xcodeproj is missing and XcodeGen isn't installed." \
        "Install Homebrew from https://brew.sh, then run this again."
    fi
  fi
  (cd "$APPLE_DIR" && xcodegen generate) || fail "Couldn't generate the Xcode project."
}

# ---- 署名チーム（無料の Apple ID でも可） ----

# キーチェーン内の最初の「Apple Development」署名証明書からチーム ID を読み取る。
# この証明書は Xcode に Apple ID を追加したときに作成される。
team_from_keychain() {
  local sha
  sha="$(security find-identity -v -p codesigning 2>/dev/null | awk '/"Apple Development/ {print $2; exit}')"
  [ -n "$sha" ] || return 1
  security find-certificate -a -Z -c "Apple Development" -p 2>/dev/null |
    awk -v want="$sha" '
      /^SHA-1 hash:/ { keep = ($3 == want); next }
      keep { print }
      keep && /END CERTIFICATE/ { exit }' |
    openssl x509 -noout -subject -nameopt multiline 2>/dev/null |
    awk -F' = ' '/organizationalUnitName/ {print $2; exit}'
}

find_team() { # $1 = "required"（必須）または "optional"（任意）
  TEAM_ID="${SHUTOUT_TEAM_ID:-}"
  if [ -z "$TEAM_ID" ] && [ -f "$TEAM_FILE" ]; then
    TEAM_ID="$(tr -d '[:space:]' <"$TEAM_FILE")"
  fi
  if [ -z "$TEAM_ID" ]; then
    TEAM_ID="$(team_from_keychain || true)"
  fi

  while [ -z "$TEAM_ID" ] && [ "$1" = "required" ]; do
    warn "Xcode needs your Apple ID to sign apps for your iPhone (a free Apple ID is fine)."
    info "1. Xcode is opening. Go to Xcode › Settings… › Accounts."
    info "2. Click + at the bottom left, choose Apple ID, and sign in."
    info "3. Select your account, click Manage Certificates…, then + › Apple Development."
    open -a "$XCODE_APP" || true
    pause_for "Do those steps in Xcode."
    TEAM_ID="$(team_from_keychain || true)"
    if [ -z "$TEAM_ID" ]; then
      warn "Still can't find a signing certificate."
      read -r -p "  If you know your Team ID (10 letters/numbers), type it here, or just press Return to look again: " TEAM_ID || exit 1
      TEAM_ID="$(printf '%s' "$TEAM_ID" | tr -d '[:space:]')"
    fi
  done

  if [ -n "$TEAM_ID" ]; then
    printf '%s\n' "$TEAM_ID" >"$TEAM_FILE"
    # バンドル ID は Apple 全体で一意である必要があるため、チーム ID を含める。
    BUNDLE_ID_PREFIX="com.shutout.$(printf '%s' "$TEAM_ID" | tr '[:upper:]' '[:lower:]')"
    ok "Signing with team $TEAM_ID"
  else
    BUNDLE_ID_PREFIX="com.shutout.local"
  fi
}

# xcodebuild を実行する。長いログはファイルに残し、エラーだけを表示する。
run_build() { # $1 = ログ名、残り = xcodebuild の引数
  local log="$BUILD_DIR/$1.log"
  shift
  mkdir -p "$BUILD_DIR"
  if ! xcodebuild -project "$PROJECT" -derivedDataPath "$BUILD_DIR/DerivedData" "$@" >"$log" 2>&1; then
    echo
    grep -E "error:|requires a provisioning profile|No Accounts|not registered|Developer Mode" "$log" | sort -u | head -15
    return 1
  fi
}
