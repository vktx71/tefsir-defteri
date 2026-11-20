"""Yerel kaynaklar: kullanicinin kendi diskindeki tefsir depolari.

Uygulamanin diger kaynaklari web sitesidir. Kullanicinin elinde hicbir
sitede bulunmayan ya da telif yuzunden dagitilamayan tefsirler olabilir;
bunlari ayet ayet HTML olarak kendi deposunda biriktirir, depoyu yerele
klonlar ve o klasoru kaynak olarak ekler. Metin kullanicinin diskinde
kalir, uygulama yalniz okur.

Depo duzeni kaynak 001 ve 008'in adres kalibiyla ayni mantiktadir:

    <depo>/tefsir-kunye.json
    <depo>/<tefsir_dizin>/<sure_no:03d>/<ayet_no:03d>.htm

Kunye dosyasi deponun kokunde durur ve hangi dizinin hangi eser oldugunu
soyler; uygulama yapilandirmasi elle duzenlenmez, depoya klasor koyup
kunyeye satir eklemek yeter:

    {
      "kaynak_adi": "Yerel Kitaplik",
      "kodlama": "utf-8",
      "capraz_atif": "bkz:",
      "dosya_kalibi": "{tefsir_dizin}/{sure_no:03d}/{ayet_no:03d}.htm",
      "tefsirler": [
        {"dizin": "safvetut-tefasir", "ad": "Safvetu't-tefasir",
         "yazar": "Muhammed Ali es-Sabuni", "itikad": "Es'ari",
         "amel": "Safii", "dil": "tr", "tam": true}
      ]
    }

Kayitli depolarin listesi (kimlik ve yol) uygulamanin ayar dizininde
`yerel-kaynaklar.json` dosyasinda tutulur. Kaynak kimlikleri 100'den
baslar ki paketle gelen kaynaklarla (001-010) carpismasin.

Onbellek yoktur: dosya her seferinde dogrudan depodan okunur, kullanici
depoyu guncelleyince degisiklik hemen gorunur. Bu davranis
CacheManager.register_local_sources ile saglanir; onbellek yoneticisi
yerel kaynagin dosya yolunu depoya cozer ve o kaynaga hicbir sey yazmaz.
"""

import codecs
import json
from pathlib import Path
from typing import Optional

from src.utils.file_utils import get_config_dir, load_json, save_json


KUNYE_DOSYASI = "tefsir-kunye.json"
KAYIT_DOSYASI = "yerel-kaynaklar.json"
ILK_YEREL_KIMLIK = 100
VARSAYILAN_DOSYA_KALIBI = "{tefsir_dizin}/{sure_no:03d}/{ayet_no:03d}.htm"
SOURCE_TYPE_LOCAL = "local"


class LocalSourceError(Exception):
    """Yerel kaynak eklenirken ya da okunurken kullaniciya soylenecek hata."""


def _registry_path() -> Path:
    return get_config_dir() / KAYIT_DOSYASI


def load_registry() -> dict:
    """Kayitli yerel depolari oku: {"100": {"base_path": "..."}, ...}."""
    path = _registry_path()
    if not path.exists():
        return {}
    try:
        data = load_json(path)
    except (OSError, json.JSONDecodeError, UnicodeDecodeError):
        return {}
    if not isinstance(data, dict):
        return {}
    return {
        str(k): v for k, v in data.items()
        if isinstance(v, dict) and v.get("base_path")
    }


def save_registry(registry: dict):
    save_json(_registry_path(), registry)


# Kaldirilan yerel kaynaklarin kimlikleri burada tutulur ve bir daha
# verilmez. Aksi halde A kitapligiyla kaydedilmis bir proje, A kaldirilip
# B eklendiginde ayni kimlikle B'nin metnini basar.
EMEKLI_KIMLIK_DOSYASI = "yerel-kaynak-kullanilmis-kimlikler.json"


def _retired_ids() -> set:
    path = get_config_dir() / EMEKLI_KIMLIK_DOSYASI
    try:
        data = load_json(path)
    except (OSError, json.JSONDecodeError, UnicodeDecodeError):
        return set()
    if not isinstance(data, list):
        return set()
    return {str(x) for x in data if str(x).isdigit()}


def _retire_id(source_id: str):
    ids = _retired_ids() | {str(source_id)}
    save_json(get_config_dir() / EMEKLI_KIMLIK_DOSYASI, sorted(ids))


def is_local_source(source_config: Optional[dict]) -> bool:
    return bool(source_config) and (
        source_config.get("source_type") == SOURCE_TYPE_LOCAL
    )


def read_kunye(base_path: Path) -> dict:
    """Depo kokundeki kunye dosyasini oku ve dogrula.

    Eksik dosya, bozuk JSON ya da bos tefsir listesi LocalSourceError
    verir; mesaj dogrudan kullaniciya gosterilebilir.
    """
    base_path = Path(base_path)
    kunye_path = base_path / KUNYE_DOSYASI
    if not base_path.is_dir():
        raise LocalSourceError(f"Depo dizini bulunamadı: {base_path}")
    if not kunye_path.is_file():
        raise LocalSourceError(
            f"Depo kökünde {KUNYE_DOSYASI} yok: {base_path}"
        )
    try:
        data = load_json(kunye_path)
    except (OSError, json.JSONDecodeError, UnicodeDecodeError) as exc:
        raise LocalSourceError(
            f"{KUNYE_DOSYASI} okunamadı: {exc}"
        ) from exc
    if not isinstance(data, dict):
        raise LocalSourceError(f"{KUNYE_DOSYASI} bir nesne olmalı")
    tefsirler = data.get("tefsirler")
    if not isinstance(tefsirler, list) or not tefsirler:
        raise LocalSourceError(
            f"{KUNYE_DOSYASI} içinde 'tefsirler' listesi boş"
        )
    for i, t in enumerate(tefsirler, 1):
        if not isinstance(t, dict) or not t.get("dizin") or not t.get("ad"):
            raise LocalSourceError(
                f"{KUNYE_DOSYASI} tefsir {i}: 'dizin' ve 'ad' zorunlu"
            )
        dizin = str(t["dizin"])
        # Depo disina cikan yol kabul edilmez
        if dizin.startswith(("/", "\\")) or ".." in Path(dizin).parts \
                or ":" in dizin:
            raise LocalSourceError(
                f"{KUNYE_DOSYASI} tefsir {i}: dizin depo içinde olmalı"
            )
    # Yanlis kodlama ya da dosya kalibi her okumada hata verirdi; ekleme
    # sirasinda reddedilir
    kodlama = data.get("kodlama")
    if kodlama is not None:
        try:
            codecs.lookup(str(kodlama))
        except LookupError as exc:
            raise LocalSourceError(
                f"{KUNYE_DOSYASI}: bilinmeyen kodlama '{kodlama}'"
            ) from exc
    kalip = data.get("dosya_kalibi")
    if kalip is not None:
        try:
            ornek = str(kalip).format(tefsir_dizin="t", sure_no=1, ayet_no=1)
        except (KeyError, IndexError, ValueError, AttributeError) as exc:
            raise LocalSourceError(
                f"{KUNYE_DOSYASI}: geçersiz dosya_kalibi '{kalip}'"
            ) from exc
        if ornek.startswith(("/", "\\")) or ".." in Path(ornek).parts:
            raise LocalSourceError(
                f"{KUNYE_DOSYASI}: dosya_kalibi depo içinde olmalı"
            )
    return data


def build_configs(source_id: str, base_path: Path, kunye: dict) -> tuple:
    """Kunyeden kaynak tanimi ve tefsir kayitlarini uret.

    Returns: (source_config, {tefsir_id: tefsir_info})
    """
    base_path = Path(base_path)
    source = {
        "id": source_id,
        "name": kunye.get("kaynak_adi") or f"Yerel Kitaplık ({base_path.name})",
        "source_type": SOURCE_TYPE_LOCAL,
        "base_path": str(base_path),
        "path_pattern": kunye.get("dosya_kalibi") or VARSAYILAN_DOSYA_KALIBI,
        "language": kunye.get("dil") or "tr",
        "encoding": kunye.get("kodlama") or "utf-8",
        "request_delay": [0, 0],
        "enabled": True,
        "cross_ref_keyword": kunye.get("capraz_atif", "bkz:"),
    }
    tefsirs = {}
    for i, t in enumerate(kunye.get("tefsirler", []), 1):
        tid = f"{source_id}-{i:03d}"
        tefsirs[tid] = {
            "id": tid,
            "source_id": source_id,
            "source_tefsir_id": str(t["dizin"]),
            "name": str(t["ad"]),
            "author": str(t.get("yazar") or ""),
            "itikad": str(t.get("itikad") or ""),
            "amel": str(t.get("amel") or ""),
            "language": str(t.get("dil") or source["language"]),
            "complete": bool(t.get("tam", True)),
        }
    return source, tefsirs


def _next_source_id(registry: dict, sources: dict) -> str:
    keys = list(registry) + list(sources) + list(_retired_ids())
    used = {int(k) for k in keys if str(k).isdigit()}
    candidate = ILK_YEREL_KIMLIK
    while candidate in used:
        candidate += 1
    return f"{candidate:03d}"


def add_local_source(base_path, sources: Optional[dict] = None) -> tuple:
    """Depoyu kayda ekle. Returns: (source_id, kunye).

    Ayni yol ikinci kez eklenmez; var olan kimlik doner.
    """
    base_path = Path(base_path).expanduser().resolve()
    kunye = read_kunye(base_path)
    registry = load_registry()
    for sid, entry in registry.items():
        if Path(entry["base_path"]).resolve() == base_path:
            return sid, kunye
    source_id = _next_source_id(registry, sources or {})
    registry[source_id] = {"base_path": str(base_path)}
    save_registry(registry)
    return source_id, kunye


def remove_local_source(source_id: str) -> bool:
    """Depoyu kayittan cikar; dosyalara dokunulmaz."""
    registry = load_registry()
    if source_id not in registry:
        return False
    del registry[source_id]
    save_registry(registry)
    _retire_id(source_id)
    return True


def load_local_configs() -> tuple:
    """Kayitli tum yerel depolari kaynak ve tefsir tanimlarina cevir.

    Depo silinmis ya da kunyesi bozulmussa uygulama cokmez: kaynak
    devre disi olarak listelenir ve uyari metni doner.

    Returns: (sources, tefsirs, warnings)
    """
    sources, tefsirs, warnings = {}, {}, []
    for source_id, entry in sorted(load_registry().items()):
        base_path = Path(entry["base_path"])
        try:
            kunye = read_kunye(base_path)
        except LocalSourceError as exc:
            warnings.append(f"Yerel kaynak {source_id}: {exc}")
            sources[source_id] = {
                "id": source_id,
                "name": f"Yerel Kitaplık ({base_path.name}) - erişilemiyor",
                "source_type": SOURCE_TYPE_LOCAL,
                "base_path": str(base_path),
                "path_pattern": VARSAYILAN_DOSYA_KALIBI,
                "language": "tr",
                "encoding": "utf-8",
                "request_delay": [0, 0],
                "enabled": False,
                "cross_ref_keyword": "bkz:",
                "error": str(exc),
            }
            continue
        source, records = build_configs(source_id, base_path, kunye)
        sources[source_id] = source
        tefsirs.update(records)
    return sources, tefsirs, warnings


def load_all_configs(config_dir: Path) -> tuple:
    """Paketle gelen yapilandirmayi yerel kaynaklarla birlestir.

    Butun giris noktalari (CLI, ana pencere, ayarlar) bunu kullanmali;
    aksi halde yerel kaynaklar bir yerde gorunup obur yerde kaybolur.
    Onbellek yoneticisine yerel kaynaklar burada tanitilir.

    Returns: (sources, tefsirs, surahs, warnings)
    """
    from src.core.cache import CacheManager

    config_dir = Path(config_dir)
    sources = load_json(config_dir / "kaynaklar.json")
    tefsirs = load_json(config_dir / "tefsirler.json")
    surahs = load_json(config_dir / "sureler.json")

    local_sources, local_tefsirs, warnings = load_local_configs()
    sources.update(local_sources)
    tefsirs.update(local_tefsirs)
    CacheManager.register_local_sources(sources)
    CacheManager.register_source_markers(sources)
    return sources, tefsirs, surahs, warnings
