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


def _prepare_frozen_environment():
    """PyInstaller paketinde WeasyPrint'in Pango kutuphanelerini bulmasi.

    Windows paketine MSYS2'den alinan GTK kutuphaneleri "gtk/bin" dizinine
    konur (bkz. packaging/windows/pango_topla.sh); WeasyPrint bu dizini
    WEASYPRINT_DLL_DIRECTORIES ile arar.
    """
    base = getattr(sys, "_MEIPASS", None)
    if not base:
        return
    gtk_bin = os.path.join(base, "gtk", "bin")
    if os.path.isdir(gtk_bin):
        os.environ.setdefault("WEASYPRINT_DLL_DIRECTORIES", gtk_bin)
        fonts_conf = os.path.join(base, "gtk", "etc", "fonts")
        if os.path.isdir(fonts_conf):
            os.environ.setdefault("FONTCONFIG_PATH", fonts_conf)
        if hasattr(os, "add_dll_directory"):
            os.add_dll_directory(gtk_bin)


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

        app = QApplication(sys.argv)
        app.setApplicationName("Tefsir Defteri")
        # Masaustu ortaminin pencereyi menu girdisiyle eslestirebilmesi
        # icin gerekir; Wayland'da gorev cubugu ikonu buna bakar.
        app.setDesktopFileName("io.github.vktx71.TefsirDefteri")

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
