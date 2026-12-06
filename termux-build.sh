#!/data/data/com.termux/files/usr/bin/bash
# OpenNetCon: đẩy project lên GitHub và build APK bằng GitHub Actions, ngay trong Termux.
# Dùng: bash termux-build.sh [đường/dẫn/OpenNetCon.zip]
set -e

REPO="OpenNetCon"
DL="$HOME/storage/downloads"
ZIP="${1:-$DL/OpenNetCon.zip}"

echo "==> Cài gói cần thiết"
pkg update -y
pkg install -y git gh unzip

if [ ! -d "$DL" ]; then
  echo "==> Cấp quyền bộ nhớ cho Termux (bấm Cho phép)"
  termux-setup-storage
  sleep 6
fi

if [ ! -f "$ZIP" ]; then
  echo "Không thấy $ZIP"
  echo "Chạy lại: bash termux-build.sh /đường/dẫn/OpenNetCon.zip"
  exit 1
fi

if ! gh auth status >/dev/null 2>&1; then
  echo "==> Đăng nhập GitHub: chọn đăng nhập bằng trình duyệt, mở github.com/login/device và nhập mã được hiển thị"
  gh auth login -h github.com -p https -w -s workflow
fi
gh auth setup-git
GH_USER="$(gh api user -q .login)"
echo "==> Đang dùng tài khoản: $GH_USER"

echo "==> Giải nén project"
cd "$HOME"
rm -rf "$REPO"
unzip -q "$ZIP" -d "$HOME"
cd "$HOME/$REPO"

echo "==> Tạo repo và đẩy code"
git init -q -b main
git config user.name "$GH_USER"
git config user.email "$GH_USER@users.noreply.github.com"
git add .
git commit -q -m "OpenNetCon: initial commit"
if gh repo view "$GH_USER/$REPO" >/dev/null 2>&1; then
  git remote add origin "https://github.com/$GH_USER/$REPO.git"
  git push -u origin main || {
    echo "Repo $GH_USER/$REPO đã có nội dung khác. Xoá repo cũ hoặc đổi REPO trong script rồi chạy lại."
    exit 1
  }
else
  gh repo create "$GH_USER/$REPO" --public --source . --remote origin --push
fi

echo "==> Chờ GitHub Actions khởi chạy"
RUN_ID=""
for i in $(seq 1 24); do
  RUN_ID="$(gh run list --repo "$GH_USER/$REPO" --limit 1 --json databaseId -q '.[0].databaseId // empty' 2>/dev/null || true)"
  [ -n "$RUN_ID" ] && break
  sleep 5
done
if [ -z "$RUN_ID" ]; then
  echo "Chưa thấy lượt build nào. Mở https://github.com/$GH_USER/$REPO/actions để xem."
  exit 1
fi

echo "==> Đang build (khoảng 5-10 phút lần đầu)"
if gh run watch "$RUN_ID" --repo "$GH_USER/$REPO" --exit-status; then
  mkdir -p "$DL"
  rm -rf "$HOME/apk-tmp"
  mkdir -p "$HOME/apk-tmp"
  gh run download "$RUN_ID" --repo "$GH_USER/$REPO" -n OpenNetCon-apk -D "$HOME/apk-tmp"
  cp "$HOME/apk-tmp"/*.apk "$DL/OpenNetCon.apk"
  echo "==> Xong! APK: $DL/OpenNetCon.apk"
  echo "    Hoặc tải ở https://github.com/$GH_USER/$REPO/releases"
  termux-open "$DL/OpenNetCon.apk" || true
else
  echo "==> Build lỗi. 80 dòng cuối của log lỗi (gửi cho Claude để sửa):"
  echo "-----------------------------------------------"
  gh run view "$RUN_ID" --repo "$GH_USER/$REPO" --log-failed | tail -n 80
  exit 1
fi
