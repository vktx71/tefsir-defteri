"""CLI arayuzu."""

import argparse
import json
import sys
from pathlib import Path

from src import __version__
from src.core.project import Project
from src.core.cache import CacheManager
from src.core.downloader import DownloadManager
from src.core.exporter import ExportManager
from src.exporters.epub_exporter import EpubExporter
from src.exporters.pdf_exporter import PdfExporter
from src.exporters.html_exporter import HtmlExporter
from src.utils.file_utils import load_json, get_resource_path, get_default_project_dir
from src.utils.cover_generator import generate_cover


def get_configs():
    """Yapilandirma dosyalarini yukle."""
    config_dir = get_resource_path("config")
    sources = load_json(config_dir / "kaynaklar.json")
    tefsirs = load_json(config_dir / "tefsirler.json")
    surahs = load_json(config_dir / "sureler.json")
    return sources, tefsirs, surahs


def cmd_new(args):
    """Yeni proje olustur."""
    sources, tefsirs, surahs = get_configs()

    # Ayetleri hazirla
    ayahs = []
    if args.ayahs == "*":
        surah_no = args.surah
        surah_info = next(
            (s for s in surahs if s["no"] == surah_no), None
        )
        if surah_info:
            for i in range(1, surah_info["ayah_count"] + 1):
                ayahs.append({"surah": surah_no, "ayah": i})
    else:
        surah_no = args.surah
        for a in args.ayahs.split(","):
            a = a.strip()
            if "-" in a:
                start, end = a.split("-")
                for i in range(int(start), int(end) + 1):
                    ayahs.append({"surah": surah_no, "ayah": i})
            else:
                ayahs.append({"surah": surah_no, "ayah": int(a)})

    # Tefsirleri hazirla
    tafsir_ids = [t.strip() for t in args.tafsirs.split(",")]

    # Proje olustur
    project = Project()
    project_dir = Path(args.path) if args.path else get_default_project_dir()

    tdp_path = project.create(
        name=args.name,
        description=args.description or "",
        project_dir=project_dir,
        ayahs=ayahs,
        tafsirs=tafsir_ids
    )

    print(f"Proje olusturuldu: {tdp_path}")

    # Kapak olustur
    cover_template = get_resource_path("resources/cover.png")
    auto_cover = project.project_dir / "auto_cover.png"
    generate_cover(
        cover_template, auto_cover,
        args.name, args.description or "",
        project.project_dir
    )

    # Indirme
    cache = CacheManager()
    dm = DownloadManager(cache, sources)
    items = dm.prepare_download_list(ayahs, tafsir_ids, tefsirs)

    if items:
        print(f"{len(items)} ayet indiriliyor...")

        def progress(cached, downloaded, remaining, item):
            total = cached + downloaded + remaining
            done = cached + downloaded
            if item:
                print(
                    f"  [{done}/{total}] "
                    f"{item.get('tafsir_name', '')} - "
                    f"Sure {item.get('surah', '')}, "
                    f"Ayet {item.get('ayah', '')}"
                )

        stats = dm.download_with_progress(items, progress)
        print(
            f"Tamamlandi: {stats['cached']} onbellekten, "
            f"{stats['downloaded']} indirildi, "
            f"{stats['errors']} hata"
        )


def cmd_export(args):
    """Projeyi disa aktar."""
    sources, tefsirs, surahs = get_configs()

    project = Project()
    project.open(Path(args.project))

    cache = CacheManager()
    export_manager = ExportManager(project, cache)
    export_manager.register_exporter(EpubExporter())
    export_manager.register_exporter(PdfExporter())
    export_manager.register_exporter(HtmlExporter())

    exporter = export_manager.get_exporter(args.format)
    if not exporter:
        print(f"Bilinmeyen format: {args.format}")
        sys.exit(1)

    output_path = (
        project.project_dir / "exports"
        / f"{project.name}{exporter.file_extension}"
    )

    # Icerik listesi
    content_list = export_manager.build_ordered_content(tefsirs, surahs)

    # Kapak
    cover_path = None
    cover_settings = project.data.get("cover_settings", {})
    if cover_settings.get("type") == "auto":
        auto_cover = project.project_dir / "auto_cover.png"
        if auto_cover.exists():
            cover_path = auto_cover

    success = exporter.export(
        project, output_path,
        content_list=content_list,
        cover_path=cover_path
    )

    if success:
        print(f"Disa aktarildi: {output_path}")
    else:
        print("Disa aktarma basarisiz.")
        sys.exit(1)


def cmd_cache(args):
    """Onbellek islemleri."""
    sources, tefsirs, surahs = get_configs()
    cache = CacheManager()

    if args.info:
        count = cache.get_cached_count()
        size = cache.get_cache_size()
        size_mb = size / (1024 * 1024)
        print(f"Onbellek: {count} dosya, {size_mb:.1f} MB")
        return

    if args.clear:
        cache.clear_cache()
        print("Onbellek temizlendi.")
        return

    # Indirme
    dm = DownloadManager(cache, sources)

    if args.all:
        # Tum tefsirlerin tum ayetlerini indir
        ayahs = []
        for s in surahs:
            for i in range(1, s["ayah_count"] + 1):
                ayahs.append({"surah": s["no"], "ayah": i})
        tafsir_ids = list(tefsirs.keys())
    else:
        # Belirtilen tefsir ve sureleri indir
        tafsir_ids = [t.strip() for t in args.tafsirs.split(",")]
        ayahs = []

        if args.surahs:
            for part in args.surahs.split(","):
                part = part.strip()
                if "-" in part:
                    start, end = part.split("-")
                    surah_range = range(int(start), int(end) + 1)
                else:
                    surah_range = [int(part)]

                for surah_no in surah_range:
                    surah_info = next(
                        (s for s in surahs if s["no"] == surah_no),
                        None
                    )
                    if surah_info:
                        for i in range(
                            1, surah_info["ayah_count"] + 1
                        ):
                            ayahs.append({
                                "surah": surah_no, "ayah": i
                            })

    items = dm.prepare_download_list(ayahs, tafsir_ids, tefsirs)
    print(f"{len(items)} ayet onbellege aliniyor...")

    def progress(cached, downloaded, remaining, item):
        total = cached + downloaded + remaining
        done = cached + downloaded
        if item:
            print(
                f"  [{done}/{total}] "
                f"{item.get('tafsir_name', '')} - "
                f"Sure {item.get('surah', '')}, "
                f"Ayet {item.get('ayah', '')}"
            )

    stats = dm.download_with_progress(items, progress)
    print(
        f"Tamamlandi: {stats['cached']} onbellekten, "
        f"{stats['downloaded']} indirildi, "
        f"{stats['errors']} hata"
    )


def create_parser() -> argparse.ArgumentParser:
    """CLI arguman ayristirici olustur."""
    parser = argparse.ArgumentParser(
        prog="tefsir-dizini",
        description="Tefsir Dizini - Kur'an tefsirlerini e-kitap olarak disa aktar"
    )
    parser.add_argument(
        "--version", action="version",
        version=f"%(prog)s {__version__}"
    )
    parser.add_argument(
        "--cli", action="store_true",
        help="CLI modunda calistir"
    )

    subparsers = parser.add_subparsers(dest="command")

    # new komutu
    new_parser = subparsers.add_parser("new", help="Yeni proje olustur")
    new_parser.add_argument("--name", required=True, help="Proje adi")
    new_parser.add_argument("--surah", type=int, required=True)
    new_parser.add_argument("--ayahs", default="*")
    new_parser.add_argument("--tafsirs", required=True)
    new_parser.add_argument("--description", default="")
    new_parser.add_argument("--path", default=None)

    # export komutu
    export_parser = subparsers.add_parser(
        "export", help="Projeyi disa aktar"
    )
    export_parser.add_argument(
        "--project", required=True, help="TDP dosya yolu"
    )
    export_parser.add_argument(
        "--format", required=True,
        choices=["epub", "pdf", "html"]
    )
    export_parser.add_argument("--no-toc", action="store_true")
    export_parser.add_argument("--no-cover", action="store_true")

    # cache komutu
    cache_parser = subparsers.add_parser(
        "cache", help="Onbellek islemleri"
    )
    cache_parser.add_argument("--tafsirs", default=None)
    cache_parser.add_argument("--surahs", default=None)
    cache_parser.add_argument("--all", action="store_true")
    cache_parser.add_argument("--info", action="store_true")
    cache_parser.add_argument("--clear", action="store_true")

    return parser


def run_cli():
    """CLI'yi calistir."""
    parser = create_parser()
    args = parser.parse_args()

    if args.command == "new":
        cmd_new(args)
    elif args.command == "export":
        cmd_export(args)
    elif args.command == "cache":
        cmd_cache(args)
    else:
        parser.print_help()
