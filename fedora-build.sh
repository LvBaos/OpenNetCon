#!/usr/bin/env bash
# OpenNetCon trên Fedora: đẩy code lên GitHub, ký APK bằng keystore riêng,
# build bằng GitHub Actions rồi tải APK về ~/Downloads.
#
#   bash fedora-build.sh                    # lần đầu: setup đầy đủ + build
#   bash fedora-build.sh update             # lần sau: commit thay đổi trong ~/OpenNetCon, push, build
#   bash fedora-build.sh update OpenNetCon.zip   # áp bản zip mới lên project rồi build
set -euo pipefail

REPO="OpenNetCon"
PROJ="$HOME/$REPO"
KSDIR="$HOME/.opennetcon-signing"
KS="$KSDIR/opennetcon-release.jks"
ALIAS="opennetcon"
OUTDIR="$HOME/Downloads"
RUN_ID=""

MODE="setup"
if [ "${1:-}" = "update" ]; then
  MODE="update"
  shift
fi
ZIP="${1:-}"

# ------------------------------------------------------------------ gói cần thiết
missing=0
for c in git gh unzip rsync openssl keytool; do
  command -v "$c" >/dev/null 2>&1 || missing=1
done
if [ "$missing" = "1" ]; then
  echo "==> Cài gói còn thiếu (cần sudo)"
  sudo dnf install -y git gh unzip rsync openssl java-21-openjdk-headless \
    || sudo dnf install -y git gh unzip rsync openssl java-17-openjdk-headless
fi

# ------------------------------------------------------------------ đăng nhập GitHub
# Cần quyền "workflow" thì mới push được file .github/workflows
if ! gh auth status >/dev/null 2>&1; then
  echo "==> Đăng nhập GitHub (mở trình duyệt, nhập mã được hiển thị)"
  gh auth login -h github.com -p https -w -s workflow
elif ! gh auth status 2>&1 | grep -q "workflow"; then
  echo "==> Bổ sung quyền workflow cho token"
  gh auth refresh -h github.com -s workflow
fi
gh auth setup-git
GH_USER="$(gh api user -q .login)"
SLUG="$GH_USER/$REPO"
echo "==> Tài khoản GitHub: $GH_USER"

# ------------------------------------------------------------------ hàm dùng chung
latest_run() {
  gh run list --repo "$SLUG" --limit 1 --json databaseId -q '.[0].databaseId // empty' 2>/dev/null || true
}

wait_new_run() {
  local prev="$1" id=""
  echo "==> Chờ GitHub Actions khởi chạy"
  for _ in $(seq 1 30); do
    id="$(latest_run)"
    if [ -n "$id" ] && [ "$id" != "$prev" ]; then
      RUN_ID="$id"
      return 0
    fi
    sleep 4
  done
  echo "Chưa thấy lượt build mới. Xem https://github.com/$SLUG/actions"
  return 1
}

build_and_download() {
  echo "==> Đang build (lần đầu khoảng 5-10 phút)"
  if gh run watch "$RUN_ID" --repo "$SLUG" --exit-status; then
    local tmp
    tmp="$(mktemp -d)"
    mkdir -p "$OUTDIR"
    gh run download "$RUN_ID" --repo "$SLUG" -n OpenNetCon-apk -D "$tmp"
    cp "$tmp"/*.apk "$OUTDIR/OpenNetCon.apk"
    rm -rf "$tmp"
    echo
    echo "==> Xong! APK đã ký: $OUTDIR/OpenNetCon.apk"
    echo "    Bản phát hành: https://github.com/$SLUG/releases"
    echo "    Cài lên điện thoại qua USB: sudo dnf install android-tools && adb install -r $OUTDIR/OpenNetCon.apk"
  else
    echo
    echo "==> Build lỗi. 80 dòng cuối của log lỗi (gửi cho Claude để sửa):"
    echo "-----------------------------------------------"
    gh run view "$RUN_ID" --repo "$SLUG" --log-failed | tail -n 80
    exit 1
  fi
}

# ------------------------------------------------------------------ update
if [ "$MODE" = "update" ]; then
  [ -d "$PROJ/.git" ] || { echo "Chưa setup. Chạy: bash fedora-build.sh"; exit 1; }
  cd "$PROJ"
  if [ -n "$ZIP" ]; then
    [ -f "$ZIP" ] || { echo "Không thấy $ZIP"; exit 1; }
    echo "==> Áp $ZIP lên project"
    tmp="$(mktemp -d)"
    unzip -q "$ZIP" -d "$tmp"
    rsync -a --exclude .git "$tmp/$REPO/" "$PROJ/"
    rm -rf "$tmp"
  fi
  PREV="$(latest_run)"
  git add -A
  if git diff --cached --quiet; then
    echo "==> Không có thay đổi, chạy lại workflow"
    gh workflow run build.yml --repo "$SLUG"
  else
    git commit -q -m "update $(date +%F-%H%M)"
    git push
  fi
  wait_new_run "$PREV"
  build_and_download
  exit 0
fi

# ------------------------------------------------------------------ setup lần đầu
ZIP="${ZIP:-$HOME/Downloads/OpenNetCon.zip}"
if [ -d "$PROJ/.git" ]; then
  echo "$PROJ đã được setup. Dùng: bash fedora-build.sh update"
  exit 1
fi
if [ ! -f "$ZIP" ]; then
  echo "Không thấy $ZIP"
  echo "Chạy lại: bash fedora-build.sh /đường/dẫn/OpenNetCon.zip"
  exit 1
fi

echo "==> Giải nén project vào $PROJ"
rm -rf "$PROJ"
unzip -q "$ZIP" -d "$HOME"

# --- khoá ký ---
mkdir -p "$KSDIR"
chmod 700 "$KSDIR"
if [ ! -f "$KS" ]; then
  echo "==> Tạo keystore ký APK tại $KSDIR"
  PASS="$(openssl rand -hex 16)"
  keytool -genkeypair -keystore "$KS" -storetype PKCS12 -alias "$ALIAS" \
    -keyalg RSA -keysize 4096 -validity 10000 \
    -storepass "$PASS" -keypass "$PASS" \
    -dname "CN=$GH_USER, OU=OpenNetCon, O=$GH_USER, C=VN" >/dev/null
  ( umask 077; printf 'alias=%s\npassword=%s\n' "$ALIAS" "$PASS" > "$KSDIR/credentials.txt" )
  chmod 600 "$KS"
else
  echo "==> Dùng keystore có sẵn: $KS"
  [ -f "$KSDIR/credentials.txt" ] || { echo "Thiếu $KSDIR/credentials.txt"; exit 1; }
  PASS="$(sed -n 's/^password=//p' "$KSDIR/credentials.txt")"
fi
echo "    Vân tay chứng chỉ (SHA-256):"
keytool -list -v -keystore "$KS" -storepass "$PASS" 2>/dev/null | grep "SHA256:" | sed 's/^ */    /'

# --- repo ---
cd "$PROJ"
git init -q -b main
git config user.name "$GH_USER"
git config user.email "$GH_USER@users.noreply.github.com"
git add -A
git commit -q -m "OpenNetCon: initial commit"

if gh repo view "$SLUG" >/dev/null 2>&1; then
  echo "==> Repo $SLUG đã tồn tại, dùng lại"
  git remote add origin "https://github.com/$SLUG.git"
else
  echo "==> Tạo repo $SLUG"
  gh repo create "$SLUG" --public --source . --remote origin
fi

# --- secrets (đặt trước khi push để lượt build đầu đã có khoá) ---
echo "==> Lưu khoá ký vào GitHub Secrets"
base64 -w0 "$KS" | gh secret set KEYSTORE_BASE64 --repo "$SLUG"
gh secret set KEYSTORE_PASSWORD --repo "$SLUG" --body "$PASS"
gh secret set KEY_ALIAS --repo "$SLUG" --body "$ALIAS"
gh secret set KEY_PASSWORD --repo "$SLUG" --body "$PASS"

# --- push và build ---
PREV="$(latest_run)"
echo "==> Đẩy code"
git push -u origin main || {
  echo "Repo $SLUG đã có nội dung khác nên không push được. Xoá repo cũ hoặc đổi REPO trong script."
  exit 1
}
wait_new_run "$PREV"
build_and_download

echo
echo "QUAN TRỌNG: sao lưu thư mục $KSDIR (keystore + mật khẩu)."
echo "Mất khoá này thì không thể cập nhật app với cùng chữ ký."
