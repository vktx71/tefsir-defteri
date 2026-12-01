"""CLI arayüzü.

Tüm komutların ayrıntılı açıklaması için: tefsir-defteri manual
veya docs/cli-manual.md dosyası.
"""

import argparse
import json
import re
import shutil
import os
import sys
import threading
from pathlib import Path
from typing import Optional

from src import __version__
from src.core.project import Project
from src.core.cache import CacheManager
from src.core import downloader
from src.core.downloader import DownloadManager
from src.core.exporter import ExportManager
from src.core.crossref_detector import CrossRefDetector
from src.i18n import tr
from src.exporters.epub_exporter import EpubExporter
from src.exporters.pdf_exporter import PdfExporter
from src.exporters.html_exporter import HtmlExporter
from src.utils.file_utils import (
    load_json, get_resource_path, get_default_project_dir,
    load_pinned, save_pinned, load_settings, remove_recent_project,
    add_recent_project, load_recent_projects,
    is_owned_project_dir, delete_project,
    find_recent_project_by_name, recent_opened_local
)
from src.utils.path_utils import (
    project_exports_dir, project_slug, safe_filename, safe_output_path
)
from src.utils.text_utils import mezhep_label
from src.utils.cover_generator import generate_cover


def get_configs():
    """Yapılandırma dosyalarını yükle (yerel kaynaklar dahil).

    Erişilemeyen yerel depo uyarısı stderr'e yazılır; komut çökmez.
    """
    from src.core.local_sources import load_all_configs
    sources, tefsirs, surahs, warnings = load_all_configs(
        get_resource_path("config")
    )
    for uyari in warnings:
        print(f"UYARI: {uyari}", file=sys.stderr)
    return sources, tefsirs, surahs


def get_cache() -> CacheManager:
    """Ayarlardaki önbellek dizinini kullanan CacheManager oluştur."""
    cache_dir = load_settings().get("cache_dir")
    if cache_dir:
        return CacheManager(Path(cache_dir).expanduser())
    return CacheManager()


# cache komutunda indirilemeyen oge kaldiginda donen cikis kodu
EXIT_DOWNLOAD_ERRORS = 2


def fail(message: str):
    """Hata mesajı yaz ve çık."""
    print(f"HATA: {message}", file=sys.stderr)
    sys.exit(1)


def print_json(data):
    """JSON çıktısı yaz (ajan entegrasyonu için)."""
    print(json.dumps(data, ensure_ascii=False, indent=2))


# ---------------------------------------------------------------
# Ayet belirtimi (spec) çözümleme
# ---------------------------------------------------------------

def parse_ayah_spec(spec: str, surahs: list) -> list:
    """Ayet belirtimini {"surah", "ayah"} listesine çevir.

    Biçim: noktalı virgülle ayrılmış sure bölümleri.
      "1"            → Fâtiha'nın tüm ayetleri
      "1:*"          → aynı
      "2:255"        → Bakara 255
      "2:1-5,255"    → Bakara 1-5 ve 255
      "1;2:255;112"  → Fâtiha tamamı, Bakara 255, İhlâs tamamı

    Geçersiz sure/ayet numarasında ValueError fırlatır.
    """
    surah_map = {s["no"]: s for s in surahs}
    ayahs = []
    seen = set()

    for segment in spec.split(";"):
        segment = segment.strip()
        if not segment:
            continue

        if ":" in segment:
            surah_part, ayah_part = segment.split(":", 1)
        else:
            surah_part, ayah_part = segment, "*"

        try:
            surah_no = int(surah_part)
        except ValueError:
            raise ValueError(f"Geçersiz sure numarası: {surah_part!r}")

        surah_info = surah_map.get(surah_no)
        if not surah_info:
            raise ValueError(f"Sure bulunamadı: {surah_no} (1-114 arası olmalı)")

        max_ayah = surah_info["ayah_count"]

        if ayah_part.strip() == "*":
            numbers = range(1, max_ayah + 1)
        else:
            numbers = []
            for part in ayah_part.split(","):
                part = part.strip()
                if not part:
                    continue
                if "-" in part:
                    start_s, end_s = part.split("-", 1)
                    start, end = int(start_s), int(end_s)
                else:
                    start = end = int(part)
                if start < 1 or end > max_ayah or start > end:
                    raise ValueError(
                        f"Geçersiz ayet aralığı: {surah_no}:{part} "
                        f"(sure {surah_info['name']} {max_ayah} ayettir)"
                    )
                numbers.extend(range(start, end + 1))

        for n in numbers:
            key = (surah_no, n)
            if key not in seen:
                seen.add(key)
                ayahs.append({"surah": surah_no, "ayah": n})

    if not ayahs:
        raise ValueError(f"Ayet belirtimi boş: {spec!r}")
    return ayahs


def resolve_tafsir_ids(arg: str, tefsirs: dict) -> list:
    """Tefsir ID listesini çöz; boşsa sabit (pinned) liste kullanılır."""
    if arg:
        ids = [t.strip() for t in arg.split(",") if t.strip()]
    else:
        ids = sorted(load_pinned())
        if not ids:
            fail("Tefsir belirtilmedi ve sabit tefsir listesi boş. "
                 "--tafsirs verin veya önce 'pin add' ile tefsir sabitleyin.")

    unknown = [t for t in ids if t not in tefsirs]
    if unknown:
        fail(f"Bilinmeyen tefsir ID'leri: {', '.join(unknown)}. "
             f"Geçerli liste için: tefsir-defteri tafsirs")
    return ids


def open_project(tdp_arg: str) -> Project:
    """TDP dosyasını aç; yoksa hata ver."""
    tdp_path = Path(tdp_arg).expanduser()
    if tdp_path.is_dir():
        # Dizin verildiyse içindeki .tdp dosyasını bul
        tdps = list(tdp_path.glob("*.tdp"))
        if len(tdps) == 1:
            tdp_path = tdps[0]
        else:
            fail(f"Dizinde tek bir .tdp dosyası bulunamadı: {tdp_path}")
    if not tdp_path.exists():
        # Yol yoksa görünen ad ya da son projeler listesindeki ad olabilir:
        # önce verilen yolun son parçasıyla, sonra tüm argümanla ara.
        bulunan = (find_recent_project_by_name(tdp_path.name)
                   or find_recent_project_by_name(tdp_arg))
        if bulunan:
            tdp_path = Path(bulunan).expanduser()
        else:
            fail(f"Proje dosyası bulunamadı: {tdp_path}")
    project = Project()
    project.open(tdp_path)
    return project


def download_items(ayahs: list, tafsir_ids: list, quiet: bool = False):
    """Eksik ayet tefsirlerini indir.

    Her ogenin sonucu terminale yazilir: indirilenler, kaynakta
    bulunamayanlar ve hata alanlar ayri ayri isaretlenir. Kosu bitince
    bulunamayanlar ve hatalar liste halinde yeniden dokulur; kullanici
    hangi ayetlerin neden eksik kaldigini gormeden belge uretmesin.
    """
    sources, tefsirs, surahs = get_configs()
    cache = get_cache()
    # Sure listesi verilmeli: sayfa tabanlı kaynaklar (tahavi.com) sure
    # adresini slug ile kurar, liste olmadan indirme yapılamaz.
    dm = DownloadManager(cache, sources, surahs)
    items = dm.prepare_download_list(ayahs, tafsir_ids, tefsirs)

    if not items:
        if not quiet:
            print("İndirilecek öge yok.")
        return {"errors": 0, "not_found": 0}

    total = len(items)
    print(f"{total} ayet tefsiri kontrol ediliyor / indiriliyor...")

    sayac = {"n": 0}
    isaret = {
        downloader.RESULT_DOWNLOADED: "indi",
        downloader.RESULT_NOT_FOUND: "yok ",
        downloader.RESULT_ERROR: "HATA",
    }

    # Her kaynak kendi thread'inde iner; sayaç ve satır yazımı kilitli
    yazim_kilidi = threading.Lock()

    def her_oge(sonuc, item, sebep):
        with yazim_kilidi:
            sayac["n"] += 1
            satir = (
                f"  [{sayac['n']}/{total}] {isaret.get(sonuc, '?')} : "
                f"{downloader.item_label(item)}"
            )
            if sebep and sonuc != downloader.RESULT_DOWNLOADED:
                satir += f" - {sebep}"
            print(satir, flush=True)

    stats = dm.download_with_progress(items, item_callback=her_oge)

    print(
        f"Tamamlandı: {stats['cached']} önbellekten, "
        f"{stats['downloaded']} indirildi, "
        f"{stats['not_found']} kaynakta yok, "
        f"{stats['errors']} hata"
    )

    def dokum(baslik: str, kayitlar: list, aciklama: str):
        if not kayitlar:
            return
        print(f"\n{baslik} ({len(kayitlar)}):")
        print(f"  {aciklama}")
        for kayit in kayitlar:
            print(f"  - {kayit['label']}")

    dokum(
        "Kaynakta bulunamayanlar",
        stats["not_found_items"],
        "Bu ayetlerin tefsiri kaynakta yok; yeniden denemek sonucu "
        "değiştirmez.",
    )
    dokum(
        "İndirilemeyenler",
        stats["error_items"],
        "Bu ayetler indirilemedi; komutu yeniden çalıştırmayı deneyin.",
    )
    return stats


def apply_cover_setting(project: Project, cover_arg: str):
    """Kapak ayarını uygula: 'auto', 'yok' veya resim dosyası yolu."""
    if cover_arg == "yok":
        project.data["cover_settings"] = {"type": "none", "custom_path": None}
        return

    if cover_arg == "auto":
        template = get_resource_path("resources/cover.png")
        output = project.project_dir / "auto_cover.png"
        generate_cover(
            template, output,
            project.data.get("name", ""),
            project.data.get("description", ""),
            project.project_dir
        )
        project.data["cover_settings"] = {"type": "auto", "custom_path": None}
        print(f"Otomatik kapak oluşturuldu: {output}")
        return

    # Özel kapak dosyası
    try:
        dest = project.set_custom_cover(Path(cover_arg).expanduser())
    except (FileNotFoundError, RuntimeError) as e:
        fail(str(e))
    print(f"Özel kapak yüklendi: {dest}")


def get_cover_path(project: Project):
    """Projenin geçerli kapak dosyası yolunu getir (yoksa None)."""
    return project.cover_path()


# ---------------------------------------------------------------
# Komutlar
# ---------------------------------------------------------------

def sandbox_gorunmez_yol(path: Path) -> Optional[str]:
    """Yol Flatpak kum havuzunun dışından görünmüyorsa açıklama döndür.

    Flatpak /tmp ve /var/tmp dizinlerini kum havuzuna özel tutar: oraya
    yazılan proje süreç bitince kaybolur, ana makinede hiç görünmez.
    """
    if not Path("/.flatpak-info").exists():
        return None
    try:
        resolved = path.expanduser().resolve()
    except OSError:
        resolved = path.expanduser()
    for gizli in (Path("/tmp"), Path("/var/tmp")):
        if resolved == gizli or gizli in resolved.parents:
            return (
                f"{path} Flatpak kum havuzuna özel bir geçici dizindir; "
                "oraya yazılan proje ana makinede görünmez ve uygulama "
                "kapanınca silinir. Ev dizininizin altında bir yol verin."
            )
    return None


def cmd_new(args):
    """Yeni proje oluştur."""
    sources, tefsirs, surahs = get_configs()

    # Ayetleri hazırla (eski --surah biçimi ile geriye uyumlu)
    if args.surah is not None:
        if args.ayahs == "*":
            spec = f"{args.surah}:*"
        else:
            spec = f"{args.surah}:{args.ayahs}"
    else:
        spec = args.ayahs
        if spec == "*":
            fail("Ayet belirtin. Örnek: --ayahs \"1\" (Fâtiha tamamı) "
                 "veya --ayahs \"2:255;112\"")

    try:
        ayahs = parse_ayah_spec(spec, surahs)
    except ValueError as e:
        fail(str(e))

    tafsir_ids = resolve_tafsir_ids(args.tafsirs, tefsirs)

    if args.grouping == "ayet":
        grouping_mode = "ayah_based"
    else:
        grouping_mode = "tafsir_based"

    project = Project()
    project_dir = (
        Path(args.path).expanduser() if args.path
        else get_default_project_dir()
    )
    uyari = sandbox_gorunmez_yol(project_dir)
    if uyari:
        fail(uyari)

    slug = project_slug(project_dir, args.name)
    if (project_dir / slug).exists():
        fail(f"Bu isimde bir proje dizini zaten var: "
             f"{project_dir / slug}")

    cover_type = "auto"
    if args.cover == "yok":
        cover_type = "none"
    elif args.cover != "auto":
        cover_type = "custom"

    tdp_path = project.create(
        name=args.name,
        description=args.description or "",
        project_dir=project_dir,
        grouping_mode=grouping_mode,
        cover_type=cover_type,
        ayahs=ayahs,
        tafsirs=tafsir_ids
    )

    print(f"Proje oluşturuldu: {tdp_path}")
    print(f"  Ayet sayısı: {len(ayahs)}, tefsir sayısı: {len(tafsir_ids)}")
    print(f"  Gruplama: {args.grouping} bazlı")

    apply_cover_setting(project, args.cover)
    project.save()
    add_recent_project(args.name, str(tdp_path))

    if not args.no_download:
        download_items(ayahs, tafsir_ids, quiet=True)


def cmd_recent(args):
    """Son projeleri listele."""
    projects = load_recent_projects().get("projects", [])

    if getattr(args, "json", False):
        print(json.dumps(projects, ensure_ascii=False, indent=2))
        return

    if not projects:
        print("Son proje kaydı yok.")
        return

    for p in projects:
        opened = recent_opened_local(p.get("last_opened") or "", "%Y-%m-%d")
        print(f"{p.get('name', '?')}  {p.get('path', '')}  {opened}")


def cmd_sources(args):
    """Kaynak listesini göster."""
    sources, _, _ = get_configs()

    if args.json:
        print_json(sources)
        return

    print("Kaynaklar:")
    for sid, info in sorted(sources.items()):
        status = "aktif" if info.get("enabled", True) else "devre dışı"
        print(f"  {sid}  {info.get('name', '?')}  "
              f"[{info.get('language', '?')}] ({status})")


def cmd_tafsirs(args):
    """Tefsir listesini göster."""
    sources, tefsirs, _ = get_configs()
    pinned = load_pinned()

    result = {}
    for tid, info in sorted(tefsirs.items()):
        source = sources.get(info.get("source_id", ""), {})
        if args.source and info.get("source_id") != args.source:
            continue
        if args.pinned and tid not in pinned:
            continue
        if not source.get("enabled", True):
            continue
        language = getattr(args, "language", None)
        if language and info.get("language") != language:
            continue
        result[tid] = info

    if args.json:
        for tid in result:
            result[tid] = dict(result[tid])
            result[tid]["pinned"] = tid in pinned
        print_json(result)
        return

    print("Tefsirler:")
    for tid, info in result.items():
        source_name = sources.get(
            info.get("source_id", ""), {}
        ).get("name", "?")
        mezhep = mezhep_label(info)
        mezhep_str = f" ({mezhep})" if mezhep else ""
        pin_str = " [sabit]" if tid in pinned else ""
        print(f"  {tid}  {info.get('name', '?')}{mezhep_str}"
              f" - {info.get('author', '?')} ({source_name})"
              f" [{info.get('language', '?')}]{pin_str}")


def cmd_kaynak(args):
    """Yerel kaynak işlemleri: listele, ekle, sil."""
    from src.core import local_sources

    if args.kaynak_command == "listele":
        sources, tefsirs, _ = get_configs()
        registry = local_sources.load_registry()
        result = {}
        for sid in sorted(registry):
            info = sources.get(sid, {})
            result[sid] = {
                "id": sid,
                "name": info.get("name", "?"),
                "base_path": registry[sid]["base_path"],
                "enabled": info.get("enabled", False),
                "error": info.get("error", ""),
                "tefsirs": [
                    tid for tid, t in sorted(tefsirs.items())
                    if t.get("source_id") == sid
                ],
            }
        if args.json:
            print_json(result)
            return
        if not result:
            print("Kayıtlı yerel kaynak yok.")
            return
        print("Yerel kaynaklar:")
        for sid, info in result.items():
            durum = "aktif" if info["enabled"] else f"erişilemiyor: {info['error']}"
            print(f"  {sid}  {info['name']}  ({info['base_path']}) [{durum}]")
            for tid in info["tefsirs"]:
                print(f"      {tid}  {tefsirs[tid]['name']}")
        return

    if args.kaynak_command == "ekle":
        sources, _, _ = get_configs()
        try:
            sid, kunye = local_sources.add_local_source(args.yerel, sources)
        except local_sources.LocalSourceError as exc:
            fail(str(exc))
        adet = len(kunye.get("tefsirler", []))
        print(f"Yerel kaynak eklendi: {sid}  {kunye.get('kaynak_adi', '')}  "
              f"({adet} tefsir)")
        return

    if args.kaynak_command == "sil":
        if local_sources.remove_local_source(args.id):
            print(f"Yerel kaynak kayıttan çıkarıldı: {args.id} "
                  f"(depo dosyalarına dokunulmadı)")
        else:
            fail(f"Kayıtlı yerel kaynak değil: {args.id}")
        return

    fail("Alt komut belirtin: listele, ekle, sil")


def cmd_surahs(args):
    """Sure listesini göster."""
    _, _, surahs = get_configs()

    if args.json:
        print_json(surahs)
        return

    print("Sureler:")
    for s in surahs:
        print(f"  {s['no']:3d}  {s['name']}  ({s['ayah_count']} ayet, "
              f"{s['revelation']})")


def cmd_pin(args):
    """Sabit tefsir listesi işlemleri."""
    _, tefsirs, _ = get_configs()
    pinned = load_pinned()

    if args.pin_command == "list" or args.pin_command is None:
        if getattr(args, "json", False):
            print_json(sorted(pinned))
            return
        if not pinned:
            print("Sabit tefsir listesi boş.")
            return
        print("Sabit tefsirler:")
        for tid in sorted(pinned):
            name = tefsirs.get(tid, {}).get("name", "(bilinmeyen)")
            print(f"  {tid}  {name}")
        return

    ids = [t.strip() for t in args.ids.split(",") if t.strip()]
    unknown = [t for t in ids if t not in tefsirs]
    if unknown:
        fail(f"Bilinmeyen tefsir ID'leri: {', '.join(unknown)}")

    if args.pin_command == "add":
        pinned.update(ids)
        save_pinned(pinned)
        print(f"Sabitlendi: {', '.join(ids)}")
    elif args.pin_command == "remove":
        missing = [t for t in ids if t not in pinned]
        if missing:
            fail(f"Zaten sabit değil: {', '.join(missing)}")
        pinned.difference_update(ids)
        save_pinned(pinned)
        print(f"Sabitten çıkarıldı: {', '.join(ids)}")


def cmd_project(args):
    """Proje işlemleri."""
    sources, tefsirs, surahs = get_configs()
    project = open_project(args.project)
    sub = args.project_command

    if sub == "info":
        data = project.data
        if args.json:
            info = {
                "path": str(project.path),
                "name": data.get("name"),
                "description": data.get("description"),
                "grouping_mode": data.get("grouping_mode"),
                "cover_settings": data.get("cover_settings"),
                "ayah_count": len(data.get("ayahs", [])),
                "ayahs": data.get("ayahs", []),
                "tafsirs": data.get("tafsir_order", []),
                "ignores": data.get("ignores", {}),
            }
            print_json(info)
            return
        print(f"Proje: {data.get('name')}")
        print(f"  Dosya: {project.path}")
        print(f"  Açıklama: {data.get('description') or '(yok)'}")
        grouping = data.get("grouping_mode")
        grouping_tr = "tefsir bazlı" if grouping == "tafsir_based" \
            else "ayet bazlı"
        print(f"  Gruplama: {grouping_tr}")
        print(f"  Kapak: {data.get('cover_settings', {}).get('type')}")
        print(f"  Ayet sayısı: {len(data.get('ayahs', []))}")
        print("  Tefsirler:")
        for tid in data.get("tafsir_order", []):
            name = tefsirs.get(tid, {}).get("name", "(bilinmeyen)")
            print(f"    {tid}  {name}")
        ignores = data.get("ignores", {})
        if ignores:
            print("  Listeleme dışı kayıtlar:")
            for tid, surah_map in ignores.items():
                for surah_no, ayah_list in surah_map.items():
                    val = "tüm sure" if ayah_list == "*" \
                        else ", ".join(str(a) for a in ayah_list)
                    print(f"    {tid} - Sure {surah_no}: {val}")
        return

    if sub == "set":
        changed = False
        if args.name is not None:
            project.data["name"] = args.name
            changed = True
            print(f"Ad güncellendi: {args.name}")
        if args.description is not None:
            project.data["description"] = args.description
            changed = True
            print("Açıklama güncellendi.")
        if args.grouping is not None:
            mode = "ayah_based" if args.grouping == "ayet" \
                else "tafsir_based"
            project.set_grouping_mode(mode)
            changed = True
            print(f"Gruplama modu: {args.grouping} bazlı")
        if args.cover is not None:
            apply_cover_setting(project, args.cover)
            changed = True
        if not changed:
            fail("Değiştirilecek bir ayar verilmedi. "
                 "--name, --description, --grouping veya --cover kullanın.")
        project.save()
        print("Proje kaydedildi.")
        return

    if sub in ("add-ayahs", "remove-ayahs"):
        try:
            ayahs = parse_ayah_spec(args.ayahs, surahs)
        except ValueError as e:
            fail(str(e))
        if sub == "add-ayahs":
            project.add_ayahs(ayahs)
            project.save()
            print(f"{len(ayahs)} ayet eklendi.")
            if not args.no_download:
                download_items(
                    ayahs, project.data.get("tafsir_order", []), quiet=True
                )
        else:
            project.remove_ayahs(ayahs)
            # İlgili listeleme dışı kayıtları da temizle
            for tid in project.data.get("tafsir_order", []):
                for a in ayahs:
                    project.remove_ignore(tid, a["surah"], ayahs=[a["ayah"]])
            project.save()
            print(f"{len(ayahs)} ayet çıkarıldı.")
        return

    if sub in ("add-tafsirs", "remove-tafsirs"):
        ids = resolve_tafsir_ids(args.tafsirs, tefsirs)
        if sub == "add-tafsirs":
            project.add_tafsirs(ids)
            project.save()
            print(f"Eklendi: {', '.join(ids)}")
            if not args.no_download:
                download_items(
                    project.data.get("ayahs", []), ids, quiet=True
                )
        else:
            project.remove_tafsirs(ids)
            project.save()
            print(f"Çıkarıldı: {', '.join(ids)}")
        return

    if sub == "order":
        ids = [t.strip() for t in args.tafsirs.split(",") if t.strip()]
        current = set(project.data.get("tafsir_order", []))
        if set(ids) != current or len(ids) != len(set(ids)):
            fail("Sıralama listesi projedeki tefsirlerin tamamını "
                 f"içermeli. Projedekiler: {', '.join(sorted(current))}")
        project.set_tafsir_order(ids)
        project.save()
        print("Tefsir sıralaması güncellendi.")
        return

    if sub in ("ignore", "unignore"):
        if args.tafsir not in project.data.get("tafsir_order", []):
            fail(f"Tefsir projede yok: {args.tafsir}")
        try:
            ayahs = parse_ayah_spec(args.ayahs, surahs)
        except ValueError as e:
            fail(str(e))
        by_surah = {}
        for a in ayahs:
            by_surah.setdefault(a["surah"], []).append(a["ayah"])
        for surah_no, ayah_list in by_surah.items():
            if sub == "ignore":
                project.set_ignore(args.tafsir, surah_no, ayahs=ayah_list)
            else:
                project.remove_ignore(args.tafsir, surah_no, ayahs=ayah_list)
        project.save()
        action = "listeleme dışı bırakıldı" if sub == "ignore" \
            else "tekrar listelenecek"
        print(f"{len(ayahs)} ayet {args.tafsir} için {action}.")
        return

    if sub == "download":
        stats = download_items(
            project.data.get("ayahs", []),
            project.data.get("tafsir_order", [])
        )
        # cache komutuyla aynı sözleşme: indirme hatası başarısız çıkış
        if stats and stats.get("errors"):
            print(
                f"HATA: {stats['errors']} öge indirilemedi.",
                file=sys.stderr,
            )
            sys.exit(EXIT_DOWNLOAD_ERRORS)
        return

    if sub == "delete":
        tdp_path = project.path
        project_name = project.data.get("name") or tdp_path.stem
        if is_owned_project_dir(tdp_path):
            target = tdp_path.parent
            notice = f"'{project_name}' projesi ve dizini silinecek: {target}"
        else:
            target = tdp_path
            notice = (
                "Proje dizini uygulamaya ait görünmüyor "
                "(başka dosyalar içeriyor olabilir). "
                f"Yalnızca proje dosyası silinecek: {target}"
            )
        if not args.yes:
            try:
                answer = input(
                    f"{notice}\nOnaylıyor musunuz? [e/H]: "
                ).strip().lower()
            except EOFError:
                # Etkileşimsiz stdin: onay yok sayılır
                answer = ""
            if answer not in ("e", "evet"):
                print("İptal edildi.")
                return
        deleted_path, _ = delete_project(tdp_path)
        print(f"Proje silindi: {project_name} ({deleted_path})")
        return

    fail("Proje alt komutu belirtin. Yardım: tefsir-defteri project -h")


def parse_only_spec(spec: str, refs: list) -> list:
    """--only degerini atif listesine cozumle.

    Kabul edilen bicimler virgulle ayrilir: sira numarasi (3), aralik
    (3-7) ya da kararli kimlik (001-001/4:28->2#1). Taninmayan deger
    hata verir; kullanici yanlis atifi sessizce eklemis olmasin.
    """
    by_index = {r.index: r for r in refs}
    by_id = {r.ref_id: r for r in refs}

    secilen = []
    gorulen = set()

    def ekle(ref):
        if ref.ref_id not in gorulen:
            gorulen.add(ref.ref_id)
            secilen.append(ref)

    for parca in spec.split(","):
        parca = parca.strip()
        if not parca:
            continue
        if parca in by_id:
            ekle(by_id[parca])
            continue
        # Kimlikte '-' gecebildigi icin aralik denemesi kimlikten sonra
        if re.fullmatch(r"\d+-\d+", parca):
            bas, son = (int(x) for x in parca.split("-"))
            bulundu = [by_index[n] for n in range(bas, son + 1)
                       if n in by_index]
            if not bulundu:
                fail(f"--only: {parca} aralığında atıf yok.")
            for ref in bulundu:
                ekle(ref)
            continue
        if parca.isdigit():
            ref = by_index.get(int(parca))
            if not ref:
                fail(f"--only: {parca} numaralı atıf yok.")
            ekle(ref)
            continue
        fail(f"--only: tanınmayan değer: {parca}")

    return secilen


def crossref_to_dict(r, ignored: bool = False) -> dict:
    """Atfi JSON ciktisi icin sozluge cevir."""
    return {
        "no": r.index,
        "id": r.ref_id,
        "ref_id": r.ref_id,
        "ignored": bool(ignored),
        "tafsir_id": r.tafsir_id,
        "tafsir_name": r.tafsir_name,
        "surah": r.surah,
        "ayah": r.ayah,
        "ref_ayah": r.ref_ayah,
        "in_project": r.in_project,
        "suspicious": r.suspicious,
        "suspicion_reason": r.suspicion_reason,
        "suspicion_note": tr.CROSSREF_SUSPECT_REASONS.get(
            r.suspicion_reason, ""
        ),
        "snippet": r.snippet,
        "context": r.context,
    }


def cmd_crossref(args):
    """Çapraz referans tarama ve uygulama."""
    project = open_project(args.project)

    # Yok sayma / geri alma: tarama gerektirmez
    if args.ignore or args.unignore:
        for ref_id in args.ignore or []:
            project.set_crossref_ignored(ref_id, True)
        for ref_id in args.unignore or []:
            project.set_crossref_ignored(ref_id, False)
        project.save()
        sonuc = (
            [{"ref_id": r, "ignored": True} for r in args.ignore or []]
            + [{"ref_id": r, "ignored": False} for r in args.unignore or []]
        )
        if args.json:
            print_json(sonuc)
        else:
            for d in sonuc:
                print(("Yok sayıldı: " if d["ignored"]
                       else "Yok sayma geri alındı: ") + d["ref_id"])
        return

    sources, tefsirs, surahs = get_configs()
    cache = get_cache()

    app_keywords = load_settings().get("crossref_keywords")
    detector = CrossRefDetector(
        cache, tefsirs, sources,
        app_keywords if isinstance(app_keywords, dict) else None,
    )
    ayahs = project.data.get("ayahs", [])
    tafsirs = project.data.get("tafsir_order", [])

    if not args.json:
        print("Çapraz referanslar taranıyor...")
    refs = detector.scan(
        ayahs, tafsirs,
        keyword_overrides=project.crossref_keywords(),
        ignored_checker=project.is_ignored
    )

    # Arayuzle ayni kural: yok sayilan atiflar varsayilan olarak gizlenir
    gizlenen = 0
    if not args.include_ignored:
        gorunen = [r for r in refs
                   if not project.is_crossref_ignored(r.ref_id)]
        gizlenen = len(refs) - len(gorunen)
        refs = gorunen

    missing = [r for r in refs if not r.in_project]

    if args.json:
        print_json([
            crossref_to_dict(r, project.is_crossref_ignored(r.ref_id))
            for r in refs
        ])
    else:
        if gizlenen:
            print(f"{gizlenen} yok sayılmış referans gizlendi; görmek için "
                  "--include-ignored kullanın.")
        if not refs:
            print("Çapraz referans bulunamadı.")
            return
        supheli = [r for r in refs if r.suspicious]
        print(f"{len(refs)} referans bulundu "
              f"({len(missing)} tanesi projede yok, "
              f"{len(supheli)} tanesi şüpheli):")
        for r in refs:
            durum = "projede" if r.in_project else "EKSİK"
            if r.suspicious:
                durum += ", " + tr.CROSSREF_SUSPECT_MARK
            if project.is_crossref_ignored(r.ref_id):
                durum += ", yok sayılmış"
            print(f"  [{r.index}] {r.tafsir_name}: Sure {r.surah} "
                  f"Ayet {r.ayah} → Ayet {r.ref_ayah} [{durum}]")
            print(f"      kimlik: {r.ref_id}")
            if r.suspicious:
                print("      şüphe sebebi: " +
                      tr.CROSSREF_SUSPECT_REASONS.get(
                          r.suspicion_reason, r.suspicion_reason))
            if r.snippet:
                print(f"      \"{r.snippet}\"")

    if not args.apply:
        # --json çıktısı ayrıştırılabilir kalmalı: yanına açıklama yazılmaz
        if missing and not args.json:
            print("Eksik ayetleri eklemek için --apply kullanın. "
                  "Tek tek seçmek için --apply --only 3,7,12 "
                  "(numaralar ya da kimlikler). Bağlamın tamamını görmek "
                  "için --json kullanın.")
        return

    if args.only:
        secilen = parse_only_spec(args.only, refs)

        def gorunur(r):
            """Hedef ayet projede ve bu tefsirde listeleniyor mu?

            Ayet başka bir tefsirin atfıyla eklenmiş olabilir; o zaman
            bu tefsirde yoksayılıdır ve iş bitmiş sayılmaz.
            """
            return r.in_project and not project.is_ignored(
                r.tafsir_id, r.surah, r.ref_ayah
            )

        eklenecek = [r for r in secilen if not gorunur(r)]
        for r in secilen:
            if gorunur(r):
                print(f"Zaten projede: [{r.index}] Sure {r.surah} "
                      f"Ayet {r.ref_ayah}")
    else:
        # Elle secim yapilmadiysa supheli atiflar eklenmez; silinmez de,
        # listede durur ve --only ile tek tek eklenebilir.
        eklenecek = [r for r in missing if not r.suspicious]
        atlanan = [r for r in missing if r.suspicious]
        if atlanan:
            print(f"{len(atlanan)} şüpheli atıf atlandı; eklemek için "
                  "--only ile numarasını verin: " +
                  ", ".join(str(r.index) for r in atlanan))

    if not eklenecek:
        print("Eklenecek eksik referans yok.")
        return

    # Aynı ayete birden çok tefsir referans verebilir:
    # ayet, yalnızca referans veren tefsirlerde listelenir.
    grouped = {}
    for r in eklenecek:
        grouped.setdefault((r.surah, r.ref_ayah), set()).add(r.tafsir_id)

    mevcut = {(a["surah"], a["ayah"]) for a in project.data.get("ayahs", [])}
    added = 0
    for (surah_no, ayah_no), referring in grouped.items():
        yeni = (surah_no, ayah_no) not in mevcut
        project.add_ayahs([{"surah": surah_no, "ayah": ayah_no}])
        for tid in project.data.get("tafsir_order", []):
            if tid in referring:
                # Bu tefsir atfı veriyor: önceki koşuda yoksayılmışsa
                # geri al, yoksa --only ile parça parça ekleyen kullanıcı
                # ilk eklediği tefsiri kaybeder.
                project.remove_ignore(tid, surah_no, ayahs=[ayah_no])
            elif yeni:
                project.set_ignore(tid, surah_no, ayahs=[ayah_no])
        added += 1
    project.save()
    print(f"{added} referans ayeti eklendi "
          f"(yalnızca referans veren tefsirlerde listelenir).")

    new_ayahs = [
        {"surah": s, "ayah": a} for (s, a) in grouped
    ]
    if not args.no_download:
        download_items(new_ayahs, project.data.get("tafsir_order", []),
                       quiet=True)


def cmd_cover(args):
    """Proje kapağını oluştur veya değiştir."""
    project = open_project(args.project)
    if args.image:
        apply_cover_setting(project, args.image)
    else:
        apply_cover_setting(project, "auto")
    project.save()


def cmd_export(args):
    """Projeyi dışa aktar."""
    sources, tefsirs, surahs = get_configs()
    project = open_project(args.project)

    cache = get_cache()
    export_manager = ExportManager(project, cache)
    export_manager.register_exporter(EpubExporter())
    export_manager.register_exporter(PdfExporter())
    export_manager.register_exporter(HtmlExporter())

    exporter = export_manager.get_exporter(args.format)
    if not exporter:
        fail(f"Bilinmeyen format: {args.format}")

    if args.output:
        output_path = Path(args.output).expanduser()
        output_path.parent.mkdir(parents=True, exist_ok=True)
    else:
        try:
            exports_dir = project_exports_dir(project.project_dir)
        except (RuntimeError, OSError) as e:
            fail(str(e))
        output_path = safe_output_path(
            exports_dir,
            project.name,
            exporter.file_extension,
            fallback=project.project_dir.name,
        )

    content_list = export_manager.build_ordered_content(
        tefsirs, surahs, merge_repeats=not args.birlestirme
    )

    cover_path = None if args.no_cover else get_cover_path(project)

    # Seçenek yalnızca açıkça verildiğinde gönderilir; verilmediğinde
    # projenin kendi dışa aktarma ayarı geçerli kalır
    options = {}
    if args.no_toc:
        options["include_toc"] = False
    if getattr(args, "no_embed_font", False):
        if args.format != "html":
            print("Uyarı: --no-embed-font yalnız HTML çıktısında geçerlidir.",
                  file=sys.stderr)
        options["embed_font"] = False
    pdf_theme = getattr(args, "pdf_theme", None)
    if pdf_theme:
        if args.format != "pdf":
            print("Uyarı: --pdf-tema yalnız PDF çıktısında geçerlidir.",
                  file=sys.stderr)
        options["pdf_theme"] = {"acik": "light", "koyu": "dark",
                                "ikisi": "both"}[pdf_theme]

    try:
        success = exporter.export(
            project, output_path,
            content_list=content_list,
            cover_path=cover_path,
            **options
        )
    except RuntimeError as e:
        fail(str(e))

    if success:
        if args.format == "pdf":
            from src.exporters.pdf_exporter import (
                default_pdf_theme, pdf_theme_outputs
            )
            yollar = [p for p, _ in pdf_theme_outputs(
                output_path, options.get("pdf_theme") or default_pdf_theme()
            )]
        else:
            yollar = [output_path]
        for yol in yollar:
            print(f"Dışa aktarıldı: {yol}")
    else:
        fail("Dışa aktarma başarısız.")


def cmd_cache(args):
    """Önbellek işlemleri."""
    sources, tefsirs, surahs = get_configs()
    cache = get_cache()

    if args.info:
        count = cache.get_cached_count()
        size = cache.get_cache_size()
        size_mb = size / (1024 * 1024)
        print(f"Önbellek: {count} dosya, {size_mb:.1f} MB")
        print(f"Dizin: {cache.cache_dir}")
        return

    if args.clear:
        cache.clear_cache()
        print("Önbellek temizlendi.")
        return

    if args.hiza_denetle:
        dm = DownloadManager(cache, sources, surahs)
        tefsir_nos = None
        if args.tafsirs:
            ids = resolve_tafsir_ids(args.tafsirs, tefsirs)
            tefsir_nos = [
                tefsirs[t]["source_tefsir_id"] for t in ids
                if tefsirs[t]["source_id"] == "006"
            ]
            if not tefsir_nos:
                fail("--hiza-denetle yalnız quran.com (006) tefsirleri içindir.")

        def ilerleme(sira, toplam, ref):
            print(f"  [{sira}/{toplam}] {ref[0]} {ref[1]}:{ref[2]}",
                  flush=True)

        stats = dm.audit_alignment("006", tefsir_nos, ilerleme)
        print(
            f"Denetlenen: {stats['checked']}, değişmeyen: "
            f"{stats['unchanged']}, düzeltilen: {stats['fixed']}, "
            f"hizasız diye silinen: {stats['removed']}, "
            f"hata: {stats['errors']}"
        )
        for no, sure, ayet in stats["removed_items"]:
            print(f"  hizasız: {no} {sure}:{ayet}")
        if stats["errors"]:
            sys.exit(EXIT_DOWNLOAD_ERRORS)
        return

    if args.temizle_hatali:
        fixed = cache.purge_invalid("005")
        print(f"Hatalı kayıt düzeltildi: {fixed}")
        return

    if args.all:
        ayahs = []
        for s in surahs:
            for i in range(1, s["ayah_count"] + 1):
                ayahs.append({"surah": s["no"], "ayah": i})
        tafsir_ids = list(tefsirs.keys())
    else:
        if not args.tafsirs:
            fail("--tafsirs, --all, --info veya --clear belirtin.")
        tafsir_ids = resolve_tafsir_ids(args.tafsirs, tefsirs)
        ayahs = []
        if not args.surahs:
            fail("--tafsirs ile birlikte --surahs belirtin (ya da --all).")
        if args.surahs:
            surah_map = {s["no"]: s for s in surahs}
            for surah_no in parse_surah_list(args.surahs, surah_map):
                surah_info = surah_map[surah_no]
                for i in range(1, surah_info["ayah_count"] + 1):
                    ayahs.append({"surah": surah_no, "ayah": i})

    stats = download_items(ayahs, tafsir_ids)
    # Ag ya da islem hatasi varsa basarisiz cikis kodu: indirmeyi izleyip
    # basarili donuste disa aktarmaya gecen betik eksik kitap uretmesin.
    # Kaynakta olmayan ayet hata sayilmaz.
    if stats and stats.get("errors"):
        print(
            f"HATA: {stats['errors']} öge indirilemedi.", file=sys.stderr
        )
        sys.exit(EXIT_DOWNLOAD_ERRORS)


def parse_surah_list(text: str, surah_map: dict) -> list:
    """"1,2,5-7" bicimindeki sure listesini dogrula ve coz."""
    result = []
    for part in text.split(","):
        part = part.strip()
        if not part:
            continue
        try:
            if "-" in part:
                start, end = part.split("-", 1)
                start, end = int(start), int(end)
            else:
                start = end = int(part)
        except ValueError:
            fail(f"Geçersiz sure listesi: {part}")
        if start > end:
            fail(f"Geçersiz sure aralığı: {part}")
        for surah_no in range(start, end + 1):
            if surah_no not in surah_map:
                fail(f"Sure numarası 1 ile 114 arasında olmalı: {surah_no}")
            result.append(surah_no)
    if not result:
        fail("Sure listesi boş.")
    return result


def cmd_manual(args):
    """Komut kılavuzunu göster."""
    manual_path = get_resource_path("docs/cli-manual.md")
    if not manual_path.exists():
        fail(f"Kılavuz dosyası bulunamadı: {manual_path}")
    print(manual_path.read_text(encoding="utf-8"))


# ---------------------------------------------------------------
# Argüman ayrıştırıcı
# ---------------------------------------------------------------

def create_parser() -> argparse.ArgumentParser:
    """CLI argüman ayrıştırıcı oluştur."""
    parser = argparse.ArgumentParser(
        prog="tefsir-defteri",
        description=(
            "Tefsir Defteri - Kur'an tefsirlerini e-kitap olarak dışa aktar. "
            "Ayrıntılı kılavuz: tefsir-defteri manual"
        )
    )
    parser.add_argument(
        "--version", action="version",
        version=f"%(prog)s {__version__}"
    )
    parser.add_argument(
        "--cli", action="store_true",
        help="CLI modunda çalıştır"
    )

    subparsers = parser.add_subparsers(dest="command")

    # new
    new_parser = subparsers.add_parser(
        "new", help="Yeni proje oluştur"
    )
    new_parser.add_argument("--name", required=True, help="Proje adı")
    new_parser.add_argument(
        "--ayahs", default="*",
        help='Ayet belirtimi. Örnek: "1" veya "2:255;112:1-4"'
    )
    new_parser.add_argument(
        "--surah", type=int, default=None,
        help="(Eski biçim) Tek sure numarası; --ayahs o sure içinde yorumlanır"
    )
    new_parser.add_argument(
        "--tafsirs", default=None,
        help="Tefsir ID listesi (virgüllü). Boşsa sabit liste kullanılır"
    )
    new_parser.add_argument("--description", default="", help="Proje açıklaması")
    new_parser.add_argument(
        "--path", default=None,
        help="Proje dizini (varsayılan: Belgeler/Tefsir Defteri Projeleri)"
    )
    new_parser.add_argument(
        "--grouping", choices=["tefsir", "ayet"], default="tefsir",
        help="Gruplama modu (varsayılan: tefsir)"
    )
    new_parser.add_argument(
        "--cover", default="auto",
        help='Kapak: "auto", "yok" veya resim dosyası yolu (varsayılan: auto)'
    )
    new_parser.add_argument(
        "--no-download", action="store_true",
        help="Oluşturduktan sonra indirme yapma"
    )

    # sources / tafsirs / surahs
    recent_parser = subparsers.add_parser(
        "recent", help="Son projeleri listele"
    )
    recent_parser.add_argument("--json", action="store_true",
                               help="JSON çıktı")

    sources_parser = subparsers.add_parser(
        "sources", help="Kaynak listesini göster"
    )
    sources_parser.add_argument("--json", action="store_true")

    tafsirs_parser = subparsers.add_parser(
        "tafsirs", help="Tefsir listesini göster"
    )
    tafsirs_parser.add_argument("--source", default=None,
                                help="Yalnızca bu kaynağın tefsirleri")
    tafsirs_parser.add_argument("--pinned", action="store_true",
                                help="Yalnızca sabit tefsirler")
    tafsirs_parser.add_argument("--language", default=None,
                                help="Yalnızca bu dildeki tefsirler (tr, ar, en, ur ...)")
    tafsirs_parser.add_argument("--json", action="store_true")

    # kaynak (yerel kaynaklar)
    kaynak_parser = subparsers.add_parser(
        "kaynak", help="Yerel kaynak ekle, sil, listele"
    )
    kaynak_sub = kaynak_parser.add_subparsers(dest="kaynak_command")
    k_list = kaynak_sub.add_parser("listele", help="Yerel kaynakları göster")
    k_list.add_argument("--json", action="store_true")
    k_add = kaynak_sub.add_parser("ekle", help="Yerel depo ekle")
    k_add.add_argument(
        "--yerel", required=True,
        help="Kökünde tefsir-kunye.json bulunan depo dizini"
    )
    k_rm = kaynak_sub.add_parser("sil", help="Yerel kaynağı kayıttan çıkar")
    k_rm.add_argument("id", help="Kaynak kimliği (örn. 100)")

    surahs_parser = subparsers.add_parser(
        "surahs", help="Sure listesini göster"
    )
    surahs_parser.add_argument("--json", action="store_true")

    # pin
    pin_parser = subparsers.add_parser(
        "pin", help="Sabit tefsir listesi işlemleri"
    )
    pin_sub = pin_parser.add_subparsers(dest="pin_command")
    pin_list = pin_sub.add_parser("list", help="Sabit tefsirleri göster")
    pin_list.add_argument("--json", action="store_true")
    pin_add = pin_sub.add_parser("add", help="Tefsir sabitle")
    pin_add.add_argument("ids", help="Tefsir ID listesi (virgüllü)")
    pin_remove = pin_sub.add_parser("remove", help="Sabitten çıkar")
    pin_remove.add_argument("ids", help="Tefsir ID listesi (virgüllü)")

    # project
    project_parser = subparsers.add_parser(
        "project", help="Proje işlemleri"
    )
    project_sub = project_parser.add_subparsers(dest="project_command")

    def add_project_arg(p):
        p.add_argument("--project", required=True, help="TDP dosya yolu")

    p_info = project_sub.add_parser("info", help="Proje bilgilerini göster")
    add_project_arg(p_info)
    p_info.add_argument("--json", action="store_true")

    p_set = project_sub.add_parser("set", help="Proje ayarlarını değiştir")
    add_project_arg(p_set)
    p_set.add_argument("--name", default=None, help="Yeni proje adı")
    p_set.add_argument("--description", default=None, help="Yeni açıklama")
    p_set.add_argument("--grouping", choices=["tefsir", "ayet"], default=None)
    p_set.add_argument(
        "--cover", default=None,
        help='"auto", "yok" veya resim dosyası yolu'
    )

    p_add_ayahs = project_sub.add_parser("add-ayahs", help="Ayet ekle")
    add_project_arg(p_add_ayahs)
    p_add_ayahs.add_argument("--ayahs", required=True, help="Ayet belirtimi")
    p_add_ayahs.add_argument("--no-download", action="store_true")

    p_rm_ayahs = project_sub.add_parser("remove-ayahs", help="Ayet çıkar")
    add_project_arg(p_rm_ayahs)
    p_rm_ayahs.add_argument("--ayahs", required=True, help="Ayet belirtimi")

    p_add_taf = project_sub.add_parser("add-tafsirs", help="Tefsir ekle")
    add_project_arg(p_add_taf)
    p_add_taf.add_argument(
        "--tafsirs", default=None,
        help="Tefsir ID listesi (boşsa sabit liste)"
    )
    p_add_taf.add_argument("--no-download", action="store_true")

    p_rm_taf = project_sub.add_parser("remove-tafsirs", help="Tefsir çıkar")
    add_project_arg(p_rm_taf)
    p_rm_taf.add_argument("--tafsirs", required=True,
                          help="Tefsir ID listesi")

    p_order = project_sub.add_parser("order", help="Tefsir sıralaması")
    add_project_arg(p_order)
    p_order.add_argument("--tafsirs", required=True,
                         help="Tüm proje tefsirleri, istenen sırada")

    p_ignore = project_sub.add_parser(
        "ignore", help="Ayetleri bir tefsir için listeleme dışı bırak"
    )
    add_project_arg(p_ignore)
    p_ignore.add_argument("--tafsir", required=True, help="Tefsir ID")
    p_ignore.add_argument("--ayahs", required=True, help="Ayet belirtimi")

    p_unignore = project_sub.add_parser(
        "unignore", help="Listeleme dışı kaydını geri al"
    )
    add_project_arg(p_unignore)
    p_unignore.add_argument("--tafsir", required=True, help="Tefsir ID")
    p_unignore.add_argument("--ayahs", required=True, help="Ayet belirtimi")

    p_download = project_sub.add_parser(
        "download", help="Projenin eksik içeriklerini indir"
    )
    add_project_arg(p_download)

    p_delete = project_sub.add_parser(
        "delete", help="Projeyi ve dizinini kalıcı olarak sil"
    )
    add_project_arg(p_delete)
    p_delete.add_argument(
        "--yes", action="store_true", help="Onay sormadan sil"
    )

    # crossref
    crossref_parser = subparsers.add_parser(
        "crossref", help="Çapraz referansları tara"
    )
    crossref_parser.add_argument("--project", required=True,
                                 help="TDP dosya yolu")
    crossref_parser.add_argument(
        "--apply", action="store_true",
        help="Eksik referans ayetlerini projeye ekle"
    )
    crossref_parser.add_argument(
        "--only", metavar="LISTE",
        help=(
            "Yalnızca seçilen atıfları ekle. Virgülle ayrılmış sıra "
            "numarası, aralık (3-7) ya da kimlik verilir; örnek: "
            "--apply --only 3,7,12"
        )
    )
    crossref_parser.add_argument("--no-download", action="store_true")
    crossref_parser.add_argument("--json", action="store_true")
    crossref_parser.add_argument(
        "--include-ignored", action="store_true",
        help="Yok sayılmış referansları da listele"
    )
    crossref_parser.add_argument(
        "--ignore", metavar="REF_ID", action="append",
        help="Referansı yok say (kimliği taramadaki ref_id); tekrarlanabilir"
    )
    crossref_parser.add_argument(
        "--unignore", metavar="REF_ID", action="append",
        help="Referansın yok sayılmasını geri al; tekrarlanabilir"
    )

    # cover
    cover_parser = subparsers.add_parser(
        "cover", help="Proje kapağını oluştur veya değiştir"
    )
    cover_parser.add_argument("--project", required=True,
                              help="TDP dosya yolu")
    cover_parser.add_argument(
        "--image", default=None,
        help="Özel kapak resmi yolu (boşsa otomatik kapak yenilenir)"
    )

    # export
    export_parser = subparsers.add_parser(
        "export", help="Projeyi dışa aktar"
    )
    export_parser.add_argument(
        "--project", required=True, help="TDP dosya yolu"
    )
    export_parser.add_argument(
        "--format", required=True,
        choices=["epub", "pdf", "html"]
    )
    export_parser.add_argument("--output", default=None,
                               help="Çıktı dosya yolu")
    export_parser.add_argument(
        "--no-toc", action="store_true",
        help=("İçindekiler ekleme (EPUB'da gezinme belgesi biçim gereği "
              "kalır, okuma sırasına konmaz)")
    )
    export_parser.add_argument("--no-cover", action="store_true",
                               help="Kapak ekleme")
    export_parser.add_argument(
        "--no-embed-font", action="store_true",
        help=("HTML'ye Amiri yazı tipini gömme (dosya yaklaşık 1,2 MB "
              "küçülür; Arapça okuyucunun yazı tipiyle gösterilir)")
    )
    export_parser.add_argument(
        "--pdf-tema", dest="pdf_theme", choices=["acik", "koyu", "ikisi"],
        default=None,
        help=("PDF teması: acik, koyu ya da ikisi (iki ayrı dosya, koyu "
              "olanın adı -koyu ekli). Verilmezse uygulama ayarı geçerli")
    )
    export_parser.add_argument(
        "--birlestirme", action="store_true",
        help=("Ardışık ayetlerde birebir aynı tefsir metnini tek bölümde "
              "birleştirme; her ayet için ayrı bölüm üret")
    )

    # cache
    cache_parser = subparsers.add_parser(
        "cache", help="Önbellek işlemleri"
    )
    cache_parser.add_argument("--tafsirs", default=None)
    cache_parser.add_argument("--surahs", default=None)
    cache_parser.add_argument("--all", action="store_true")
    cache_parser.add_argument("--info", action="store_true")
    cache_parser.add_argument("--clear", action="store_true")
    cache_parser.add_argument(
        "--hiza-denetle", action="store_true",
        help=("Önbellekteki quran.com (006) kayıtlarını yeniden sorgula; "
              "kayık gruptan kalmış yanlış metni düzelt ya da sil "
              "(--tafsirs ile daraltılabilir)")
    )
    cache_parser.add_argument(
        "--temizle-hatali", action="store_true",
        help=("Altafsir'den tefsiri olmayan ayet için sitenin tüm sayfası "
              "olarak kaydedilmiş hatalı kayıtları 'kaynakta yok' "
              "işaretçisine çevir")
    )

    # manual
    subparsers.add_parser("manual", help="Komut kılavuzunu göster")

    return parser


_COMMANDS = {
    "new": cmd_new,
    "recent": cmd_recent,
    "sources": cmd_sources,
    "tafsirs": cmd_tafsirs,
    "surahs": cmd_surahs,
    "kaynak": cmd_kaynak,
    "pin": cmd_pin,
    "project": cmd_project,
    "crossref": cmd_crossref,
    "cover": cmd_cover,
    "export": cmd_export,
    "cache": cmd_cache,
    "manual": cmd_manual,
}


def run_cli():
    """CLI'yi çalıştır."""
    parser = create_parser()
    args = parser.parse_args()

    handler = _COMMANDS.get(args.command)
    if not handler:
        parser.print_help()
        return
    try:
        handler(args)
    except BrokenPipeError:
        # "manual | head" gibi kullanimda okuyan taraf kapandi
        try:
            sys.stdout = open(os.devnull, "w")
        except OSError:
            pass
        sys.exit(0)
    except KeyboardInterrupt:
        sys.exit(130)
    except (RuntimeError, ValueError, OSError, RecursionError) as e:
        # Belgelendigi gibi hata "HATA:" onekiyle yazilir, iz dokumu
        # basilmaz
        fail(str(e) or type(e).__name__)
