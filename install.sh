#!/usr/bin/env bash
#
# Tefsir Defteri - Arch tabanli (CachyOS) sistem kurulum ve guncelleme betigi
#
# Bu betik uygulamayi /opt altina kurar, izole bir Python sanal ortami
# olusturur, sistem menusune ekler ve /usr/bin altina baslatici koyar.
# Uygulama zaten kuruluysa kaynaklari ve bagimliliklari gunceller.
#
# Kullanim:
#   ./install.sh            Kurulum veya guncelleme yapar
#   ./install.sh --uninstall   Uygulamayi sistemden kaldirir
#
set -euo pipefail

# ---------------------------------------------------------------------------
# Ayarlar
# ---------------------------------------------------------------------------
APP_ID="tefsir-defteri"
APP_NAME="Tefsir Defteri"
INSTALL_DIR="/opt/${APP_ID}"
VENV_DIR="${INSTALL_DIR}/venv"
LAUNCHER="/usr/bin/${APP_ID}"
DESKTOP_FILE="/usr/share/applications/${APP_ID}.desktop"
ICON_TARGET="${INSTALL_DIR}/icon.png"

# Betigin bulundugu dizin (kaynak proje koku)
SRC_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# Sistem bagimliliklari (pacman)
#  - weasyprint icin: pango cairo gdk-pixbuf2 libffi fontconfig
#  - Qt6 / WebEngine calisma zamani icin: nss ve X kutuphaneleri
#  - yazi tipleri: fontconfig'te hic yazi tipi yoksa WeasyPrint PDF
#    uretirken cokuyor; Arapca metin icin de yazi tipi gerekiyor.
#    Arapca Noto yuzleri (NotoNaskhArabic, NotoSansArabic, NotoKufiArabic)
#    Arch'ta ayri bir pakette degil, noto-fonts icinde gelir.
#    ttf-scheherazade-new ise Kur'an metnine uygun naskh yuzudur.
SYS_PACKAGES=(
  python
  pango cairo gdk-pixbuf2 libffi fontconfig
  nss libxkbcommon libxcomposite libxdamage libxrandr
  libxcursor libxi libxtst alsa-lib dbus
  noto-fonts ttf-scheherazade-new
)

# Python bagimliliklari (pyproject.toml ile ayni)
PY_PACKAGES=(
  PyQt6 PyQt6-WebEngine beautifulsoup4 lxml
  ebooklib weasyprint requests Pillow
)

# ---------------------------------------------------------------------------
# Ciktilar (ekran okuyucu dostu, sade metin)
# ---------------------------------------------------------------------------
say()  { printf '%s\n' "$*"; }
info() { printf '[bilgi] %s\n' "$*"; }
ok()   { printf '[tamam] %s\n' "$*"; }
warn() { printf '[uyari] %s\n' "$*"; }
err()  { printf '[hata] %s\n' "$*" >&2; }

# ---------------------------------------------------------------------------
# Yetki hazirligi
#   Once mevcut sudo yetkisi var mi diye bakar. Yoksa kullaniciya
#   parolanin istenecegini haber verir, evet/hayir onayi alir, ardindan
#   parolayi bir kez ister ve arka planda canli tutar. Boylece kurulum
#   boyunca zaman asimi olmaz ve parola tekrar sorulmaz.
# ---------------------------------------------------------------------------
SUDO_KEEPALIVE_PID=""

ensure_sudo() {
  # Root olarak calisiyorsak sudo gerekmez
  if [ "$(id -u)" -eq 0 ]; then
    return 0
  fi

  # Onbellekte gecerli bir yetki zaten varsa dogrudan devam
  if sudo -n true 2>/dev/null; then
    info "Yonetici yetkisi zaten mevcut, parola istenmeyecek."
    start_sudo_keepalive
    return 0
  fi

  say ""
  say "Kurulumun bazi adimlari yonetici (sudo) yetkisi gerektiriyor:"
  say "  - sistem paketlerinin kurulmasi"
  say "  - dosyalarin /opt ve /usr altina yazilmasi"
  say ""
  say "Birazdan sistem parolaniz bir kez istenecek. Hazir misiniz? (evet/hayir)"

  local cevap
  read -r cevap
  case "$cevap" in
    e|E|evet|Evet|EVET|h|H|hi|hii|yes|y|Y)
      ;;
    *)
      err "Onay alinamadi. Kurulum iptal edildi."
      exit 1
      ;;
  esac

  say "Lutfen parolanizi girin:"
  if ! sudo -v; then
    err "Yonetici yetkisi alinamadi. Kurulum iptal edildi."
    exit 1
  fi
  ok "Yetki alindi."
  start_sudo_keepalive
}

# Sudo onbellegini kurulum bitene kadar canli tutar
start_sudo_keepalive() {
  [ "$(id -u)" -eq 0 ] && return 0
  ( while true; do
      sudo -n true 2>/dev/null || exit
      sleep 50
      kill -0 "$$" 2>/dev/null || exit
    done ) &
  SUDO_KEEPALIVE_PID=$!
}

stop_sudo_keepalive() {
  if [ -n "${SUDO_KEEPALIVE_PID}" ]; then
    kill "${SUDO_KEEPALIVE_PID}" 2>/dev/null || true
    SUDO_KEEPALIVE_PID=""
  fi
}

# Yetkili komut calistirici
run_root() {
  if [ "$(id -u)" -eq 0 ]; then
    "$@"
  else
    sudo "$@"
  fi
}

cleanup() {
  stop_sudo_keepalive
}
trap cleanup EXIT

# ---------------------------------------------------------------------------
# Surum okuma
# ---------------------------------------------------------------------------
read_version() {
  # $1: src/__init__.py yolu -> __version__ degerini yazar
  local f="$1"
  [ -f "$f" ] || { echo ""; return; }
  sed -n 's/^__version__ *= *"\(.*\)"/\1/p' "$f" | head -n1
}

# ---------------------------------------------------------------------------
# Kaldirma
# ---------------------------------------------------------------------------
uninstall() {
  if [ ! -d "$INSTALL_DIR" ] && [ ! -f "$LAUNCHER" ] && [ ! -f "$DESKTOP_FILE" ]; then
    warn "Uygulama zaten kurulu degil."
    exit 0
  fi
  say "Kaldirilacak: $APP_NAME"
  ensure_sudo
  run_root rm -rf "$INSTALL_DIR"
  run_root rm -f "$LAUNCHER"
  run_root rm -f "$DESKTOP_FILE"
  run_root update-desktop-database /usr/share/applications 2>/dev/null || true
  ok "$APP_NAME sistemden kaldirildi."
  exit 0
}

# ---------------------------------------------------------------------------
# Sistem bagimliliklari
# ---------------------------------------------------------------------------
install_system_deps() {
  if ! command -v pacman >/dev/null 2>&1; then
    err "pacman bulunamadi. Bu betik Arch tabanli sistemler icindir."
    exit 1
  fi
  info "Sistem paketleri denetleniyor ve gerekliler kuruluyor..."

  # Depoda karsiligi olmayan bir paket adi (or. dagitimlar arasi ad
  # farkliliklari) tum kurulumu dusurmesin: once elemeden gecir, eksik
  # olanlari bildirip devam et.
  local mevcut=() eksik=()
  local paket
  for paket in "${SYS_PACKAGES[@]}"; do
    if pacman -Si "$paket" >/dev/null 2>&1 || pacman -Qi "$paket" >/dev/null 2>&1; then
      mevcut+=("$paket")
    else
      eksik+=("$paket")
    fi
  done

  if [ ${#eksik[@]} -gt 0 ]; then
    warn "Su paketler depolarda bulunamadi, atlaniyor: ${eksik[*]}"
    warn "Kurulum devam ediyor; eksik yazi tipi varsa PDF ciktisi etkilenebilir."
  fi

  if [ ${#mevcut[@]} -gt 0 ]; then
    run_root pacman -S --needed --noconfirm "${mevcut[@]}"
  fi
  ok "Sistem paketleri hazir."
}

# ---------------------------------------------------------------------------
# Kaynaklari /opt altina kopyalama
# ---------------------------------------------------------------------------
copy_sources() {
  info "Uygulama dosyalari ${INSTALL_DIR} altina kopyalaniyor..."
  run_root mkdir -p "$INSTALL_DIR"

  local excludes=(
    --exclude 'venv/'
    --exclude '.git/'
    --exclude '__pycache__/'
    --exclude '*.pyc'
    --exclude '.pytest_cache/'
    --exclude 'tests/'
    --exclude '.vscode/'
    --exclude '.devcontainer/'
    --exclude 'packaging/build/'
    --exclude 'packaging/dist/'
    # Gelistirme ve proje yonetimi dosyalari kurulu uygulamaya gitmez
    --exclude 'ai-box/'
    --exclude 'graft/'
    --exclude '.claude/'
    --exclude '.idea/'
    --exclude '*.egg-info/'
    # Koktaki buyuk kapak gorseli kullanilmiyor (resources/cover.png var)
    --exclude '/cover.png'
  )

  if command -v rsync >/dev/null 2>&1; then
    # venv haric mevcut icerigi silerek senkronize et (--delete),
    # ama /opt/.../venv korunur cunku exclude edildi.
    run_root rsync -a --delete "${excludes[@]}" "${SRC_DIR}/" "${INSTALL_DIR}/"
  else
    # rsync yoksa cp ile: once eski kaynaklari temizle (venv haric)
    run_root find "$INSTALL_DIR" -mindepth 1 -maxdepth 1 \
      ! -name 'venv' ! -name 'icon.png' -exec rm -rf {} +
    run_root cp -a "${SRC_DIR}/src"     "${INSTALL_DIR}/"
    run_root cp -a "${SRC_DIR}/config"  "${INSTALL_DIR}/"
    run_root cp -a "${SRC_DIR}/resources" "${INSTALL_DIR}/"
    # Kilavuz (manual komutu ve Yardim menusu) docs altindadir
    run_root cp -a "${SRC_DIR}/docs"    "${INSTALL_DIR}/"
    [ -f "${SRC_DIR}/pyproject.toml" ] && run_root cp -a "${SRC_DIR}/pyproject.toml" "${INSTALL_DIR}/"
    [ -f "${SRC_DIR}/constraints.txt" ] && run_root cp -a "${SRC_DIR}/constraints.txt" "${INSTALL_DIR}/"
    local lock
    for lock in requirements-lock-linux.txt requirements-lock-tools-linux.txt; do
      [ -f "${SRC_DIR}/${lock}" ] && run_root cp -a "${SRC_DIR}/${lock}" "${INSTALL_DIR}/"
    done
    [ -f "${SRC_DIR}/LICENSE" ] && run_root cp -a "${SRC_DIR}/LICENSE" "${INSTALL_DIR}/"
  fi
  ok "Dosyalar kopyalandi."
}

# ---------------------------------------------------------------------------
# Python sanal ortami ve bagimliliklar
# ---------------------------------------------------------------------------
setup_venv() {
  if [ ! -x "${VENV_DIR}/bin/python" ]; then
    info "Python sanal ortami olusturuluyor..."
    run_root python -m venv "$VENV_DIR"
  else
    info "Mevcut sanal ortam kullanilacak."
  fi

  local tools_lock="${INSTALL_DIR}/requirements-lock-tools-linux.txt"
  local app_lock="${INSTALL_DIR}/requirements-lock-linux.txt"

  info "Kurulum araclari hazirlaniyor..."
  # pip ve wheel her kurulumda en yeni surume cekilirse ayni uygulama
  # etiketi farkli tarihlerde farkli araclarla kurulur. Kilit dosyasi
  # varsa artefakt ozetleri de dogrulanir (--require-hashes); boylece
  # ayni surum numarasiyla yeniden yayimlanmis ya da ayna uzerinde
  # degistirilmis bir tekerlek sessizce kurulmaz.
  if [ -f "$tools_lock" ]; then
    run_root "${VENV_DIR}/bin/python" -m pip install --upgrade \
      --require-hashes -r "$tools_lock" >/dev/null
  elif [ -f "${INSTALL_DIR}/constraints.txt" ]; then
    warn "Hash kilidi bulunamadi, yalnizca surum kilidi uygulanacak."
    run_root "${VENV_DIR}/bin/python" -m pip install --upgrade \
      -c "${INSTALL_DIR}/constraints.txt" pip wheel setuptools >/dev/null
  else
    run_root "${VENV_DIR}/bin/python" -m pip install --upgrade \
      pip wheel >/dev/null
  fi

  info "Python bagimliliklari kuruluyor (biraz surebilir)..."
  # Once hash'li kilit denenir; yoksa test edilmis surumler
  # constraints.txt ile sabitlenir
  if [ -f "$app_lock" ]; then
    run_root "${VENV_DIR}/bin/python" -m pip install \
      --require-hashes -r "$app_lock"
  elif [ -f "${INSTALL_DIR}/constraints.txt" ]; then
    warn "Hash kilidi bulunamadi, yalnizca surum kilidi uygulanacak."
    run_root "${VENV_DIR}/bin/python" -m pip install \
      -c "${INSTALL_DIR}/constraints.txt" "${PY_PACKAGES[@]}"
  else
    warn "constraints.txt bulunamadi, surum kilidi olmadan kuruluyor."
    run_root "${VENV_DIR}/bin/python" -m pip install "${PY_PACKAGES[@]}"
  fi
  ok "Bagimliliklar kuruldu."
}

# ---------------------------------------------------------------------------
# Baslatici, ikon ve masaustu girdisi
# ---------------------------------------------------------------------------
install_launcher() {
  info "Baslatici olusturuluyor: ${LAUNCHER}"
  local tmp
  tmp="$(mktemp)"
  cat > "$tmp" <<EOF
#!/usr/bin/env bash
# ${APP_NAME} baslatici
# Calisma dizini degistirilmez: komut satirinda verilen goreli yollar
# (orn. --project ./x.tdp) kullanicinin bulundugu dizine gore cozulur.
# Uygulama dizini arama yolunun basina konur; bulunulan dizindeki baska
# bir "src" paketi yuklenmez.
exec "${VENV_DIR}/bin/python" -c 'import sys; sys.path.insert(0, sys.argv.pop(1)); from src.main import main; main()' "${INSTALL_DIR}" "\$@"
EOF
  run_root install -Dm755 "$tmp" "$LAUNCHER"
  rm -f "$tmp"
  ok "Baslatici hazir. Terminalden '${APP_ID}' komutuyla calistirabilirsiniz."
}

install_icon() {
  local source_icon=""
  [ -f "${SRC_DIR}/resources/cover.png" ] && source_icon="${SRC_DIR}/resources/cover.png"
  [ -z "$source_icon" ] && [ -f "${SRC_DIR}/cover.png" ] && source_icon="${SRC_DIR}/cover.png"
  [ -z "$source_icon" ] && { warn "Ikon bulunamadi, atlaniyor."; return; }

  # Menude hizli yuklensin diye ikonu kucultmeyi dene (ImageMagick varsa)
  if command -v magick >/dev/null 2>&1; then
    local tmp; tmp="$(mktemp --suffix=.png)"
    magick "$source_icon" -resize 256x256 "$tmp" 2>/dev/null \
      && run_root install -Dm644 "$tmp" "$ICON_TARGET" \
      || run_root install -Dm644 "$source_icon" "$ICON_TARGET"
    rm -f "$tmp"
  else
    run_root install -Dm644 "$source_icon" "$ICON_TARGET"
  fi
  ok "Ikon yerlestirildi."
}

install_desktop() {
  info "Masaustu menusu girdisi olusturuluyor..."
  local tmp; tmp="$(mktemp)"
  cat > "$tmp" <<EOF
[Desktop Entry]
Type=Application
Version=1.0
Name=${APP_NAME}
GenericName=Tefsir e-kitap araci
Comment=Kur'an tefsirlerini indirip e-kitap olarak disa aktarir
Exec=${LAUNCHER} %U
Icon=${ICON_TARGET}
Terminal=false
Categories=Office;Education;Viewer;
StartupWMClass=${APP_NAME}
Keywords=tefsir;kuran;epub;e-kitap;
EOF
  run_root install -Dm644 "$tmp" "$DESKTOP_FILE"
  rm -f "$tmp"
  run_root update-desktop-database /usr/share/applications 2>/dev/null || true
  ok "Menu girdisi eklendi."
}

# ---------------------------------------------------------------------------
# Ana akis
# ---------------------------------------------------------------------------
main() {
  if [ "${1:-}" = "--uninstall" ] || [ "${1:-}" = "-u" ]; then
    uninstall
  fi

  say "==============================================="
  say " ${APP_NAME} - kurulum ve guncelleme"
  say "==============================================="

  # Kaynak dogrulama
  if [ ! -f "${SRC_DIR}/src/__init__.py" ]; then
    err "Kaynak dosyalari bulunamadi. Betigi proje kok dizininden calistirin."
    exit 1
  fi

  local new_ver cur_ver
  new_ver="$(read_version "${SRC_DIR}/src/__init__.py")"
  cur_ver="$(read_version "${INSTALL_DIR}/src/__init__.py")"

  local mode="Kurulum"
  if [ -n "$cur_ver" ]; then
    mode="Guncelleme"
    say "Kurulu surum : ${cur_ver}"
    say "Yeni surum   : ${new_ver}"
    if [ "$cur_ver" = "$new_ver" ]; then
      warn "Ayni surum zaten kurulu (${cur_ver}). Yine de dosyalar yenilenecek."
    fi
  else
    say "Kurulacak surum: ${new_ver}"
  fi
  say "Islem turu: ${mode}"
  say ""

  # Yetkiyi burada, herhangi bir sudo isleminden ONCE hazirla
  ensure_sudo

  install_system_deps
  copy_sources
  setup_venv
  install_icon
  install_launcher
  install_desktop

  say ""
  ok "${mode} tamamlandi. ${APP_NAME} ${new_ver} kullanima hazir."
  say "Baslatmak icin: uygulama menusu ya da terminalde '${APP_ID}'"
}

main "$@"
