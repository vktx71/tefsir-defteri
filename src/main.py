"""Uygulama giriş noktası."""

import os
import sys

from src.cli import create_parser, run_cli


def _prepare_console_encoding():
    """Windows konsolu varsayilan olarak cp1252 kullanir; Turkce ve
    Arapca cikti UnicodeEncodeError ile duser. Akislari UTF-8'e cevir."""
    for stream in (sys.stdout, sys.stderr):
        if stream is not None and hasattr(stream, "reconfigure"):
            try:
                stream.reconfigure(encoding="utf-8", errors="replace")
            except (ValueError, OSError):
                pass


def _set_native_env(name: str, value: str) -> list:
    """Ortam değişkenini Windows'taki C çalışma zamanlarına da yaz.

    `os.environ` ataması yalnız Win32 ortamını ve Python'un bağlı olduğu
    UCRT kopyasını günceller. MSYS2 mingw64 DLL'leri (fontconfig dahil)
    msvcrt.dll'e bağlıdır; msvcrt'nin `getenv` kopyası süreç başında
    alındığı için yeni değeri görmez. Bu yüzden değer her yüklü CRT'ye
    `_wputenv` ile ayrıca yazılır. Yazılabilen CRT adlarını döndürür.
    """
    os.environ[name] = value
    if sys.platform != "win32":
        return []
    try:
        import ctypes
    except ImportError:
        # _ctypes yuklenemezse (eksik libffi gibi) uygulama yine acilsin;
        # PDF disa aktarimi yalniz uyariyla devam eder.
        return []

    yazilan = []
    for crt in ("msvcrt", "ucrtbase"):
        try:
            fn = getattr(ctypes.cdll, crt)._wputenv
        except (OSError, AttributeError):
            continue
        fn.argtypes = [ctypes.c_wchar_p]
        fn.restype = ctypes.c_int
        if fn(f"{name}={value}") == 0:
            yazilan.append(crt)
    return yazilan


def _prepare_frozen_environment():
    """PyInstaller paketinde WeasyPrint'in Pango kutuphanelerini bulmasi.

    Windows paketine MSYS2'den alinan GTK kutuphaneleri "gtk/bin" dizinine
    konur (bkz. packaging/windows/pango_topla.sh); WeasyPrint bu dizini
    WEASYPRINT_DLL_DIRECTORIES ile arar. Fontconfig ayar dosyasi
    "gtk/etc/fonts" altindadir; FONTCONFIG_PATH ve FONTCONFIG_FILE
    msvcrt'ye de yazilir (bkz. _set_native_env).
    """
    base = getattr(sys, "_MEIPASS", None)
    if not base:
        return
    gtk_bin = os.path.join(base, "gtk", "bin")
    if os.path.isdir(gtk_bin):
        # DLL arama yolu ctypes ve fontconfig ayarindan once eklenmeli.
        if hasattr(os, "add_dll_directory"):
            os.add_dll_directory(gtk_bin)
        # Paket kendi kitaplıklarını kullanır: makinedeki GTK/MSYS2/GIMP
        # kurulumunun değişkenleri sürüm uyuşmazlığı ve yanlış yazı tipi
        # getirirdi, bu yüzden var olan değer ezilir
        os.environ["WEASYPRINT_DLL_DIRECTORIES"] = gtk_bin
        fonts_conf = os.path.join(base, "gtk", "etc", "fonts")
        if os.path.isdir(fonts_conf):
            _set_native_env("FONTCONFIG_PATH", fonts_conf)
            conf_file = os.path.join(fonts_conf, "fonts.conf")
            if os.path.isfile(conf_file):
                _set_native_env("FONTCONFIG_FILE", conf_file)


_HATA_GUNLUGU_SINIRI = 512 * 1024
_hook_busy = False


def _log_uncaught(text: str):
    """Hata dökümünü veri dizinindeki günlüğe ekle; günlük yolunu döndür."""
    from datetime import datetime
    from src.utils.file_utils import get_data_dir
    try:
        path = get_data_dir() / "hata-gunlugu.txt"
        path.parent.mkdir(parents=True, exist_ok=True)
        if path.exists() and path.stat().st_size > _HATA_GUNLUGU_SINIRI:
            path.unlink()
        with open(path, "a", encoding="utf-8") as f:
            f.write(f"--- {datetime.now().isoformat(timespec='seconds')}\n")
            f.write(text)
        return path
    except OSError:
        return None


def _handle_uncaught(exc_type, exc, tb):
    """Yakalanmayan istisnayı günlüğe yaz ve kullanıcıya göster.

    PyQt6 bir Qt yuvasında yakalanmayan istisnada süreci sonlandırır;
    kaydedilmemiş değişiklikler kaybolur. Bu kanca istisnayı yutar,
    döküm günlüğe yazılır ve uygulama açık kalır.
    """
    global _hook_busy
    if issubclass(exc_type, KeyboardInterrupt):
        sys.__excepthook__(exc_type, exc, tb)
        return
    import traceback
    text = "".join(traceback.format_exception(exc_type, exc, tb))
    try:
        sys.stderr.write(text)
    except (OSError, ValueError, AttributeError):
        pass
    log_path = _log_uncaught(text)
    if _hook_busy:
        return
    _hook_busy = True
    try:
        from PyQt6.QtWidgets import QApplication
        if QApplication.instance() is not None:
            from src.gui import msgbox
            from src.i18n import tr
            msgbox.warning(
                None, tr.ERROR,
                tr.UNEXPECTED_ERROR.format(exc, log_path or "-")
            )
    except Exception:
        pass
    finally:
        _hook_busy = False


def main():
    """Ana giriş noktası."""
    _prepare_console_encoding()
    _prepare_frozen_environment()
    parser = create_parser()
    args, remaining = parser.parse_known_args()

    # CLI modu veya alt komut varsa CLI çalıştır
    if args.cli or args.command:
        run_cli()
        return

    # GUI modu
    try:
        from PyQt6.QtWidgets import QApplication
        from src.gui.main_window import MainWindow
        from src.gui.themes import get_theme_stylesheet
        from src.utils.file_utils import load_settings

        # Önizlemedeki gömülü yazı tipi şeması uygulamadan önce tanıtılmalı
        from src.utils.fonts import register_font_scheme
        register_font_scheme()

        # QtWebEngine Linux'ta okuma panelini ekran okuyucuya (Orca)
        # ancak bu degisken tanimliysa acar
        if sys.platform.startswith("linux"):
            os.environ.setdefault(
                "QTWEBENGINE_ENABLE_LINUX_ACCESSIBILITY", "1"
            )

        app = QApplication(sys.argv)
        sys.excepthook = _handle_uncaught
        app.setApplicationName("Tefsir Defteri")
        # Masaustu ortaminin pencereyi menu girdisiyle eslestirebilmesi
        # icin gerekir; Wayland'da gorev cubugu ikonu buna bakar.
        app.setDesktopFileName("io.github.vktx71.TefsirDefteri")

        # Gömülü Arapça yazı tipi (Amiri) Qt'ye tanıtılır
        from src.utils.fonts import register_qt_fonts
        register_qt_fonts()

        # Tema
        settings = load_settings()
        theme = settings.get("theme", "dark")
        app.setStyleSheet(get_theme_stylesheet(theme))

        window = MainWindow()
        window.show()

        sys.exit(app.exec())

    except ImportError as e:
        print(f"GUI başlatılırken hata: {e}")
        print("PyQt6 yüklü olmayabilir. --cli parametresiyle CLI modunu deneyin.")
        sys.exit(1)


if __name__ == "__main__":
    main()
