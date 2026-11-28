"""Partner Center kimliklerini XML olarak güvenle işle; sürümü Store biçimine getir."""

import argparse
from pathlib import Path
import re
import xml.etree.ElementTree as ET

FOUNDATION = "http://schemas.microsoft.com/appx/manifest/foundation/windows10"
ET.register_namespace("", FOUNDATION)
ET.register_namespace("uap", "http://schemas.microsoft.com/appx/manifest/uap/windows10")
ET.register_namespace("rescap", "http://schemas.microsoft.com/appx/manifest/foundation/windows10/restrictedcapabilities")


def render_manifest(template: Path, destination: Path, name: str,
                    publisher: str, version: str) -> None:
    """Yer tutucuları değiştir; eksik/geçersiz kimlikle paket üretme."""
    if not re.fullmatch(r"[A-Za-z0-9.-]{3,50}", name):
        raise ValueError("MSIX_PACKAGE_NAME geçerli bir Partner Center paket adı olmalı")
    if not publisher.startswith("CN=") or "__" in publisher:
        raise ValueError("MSIX_PUBLISHER Partner Center yayımcı kimliği olmalı (CN=...)")
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:\.0)?", version):
        raise ValueError("Store sürümü major.minor.patch veya major.minor.patch.0 olmalı")
    parts = [int(part) for part in version.split(".")]
    if len(parts) == 3:
        parts.append(0)
    # Proje 0.x sürümlerini kullanıyor; Store ilk bileşende sıfır kabul etmez.
    # Daima +1 uygulamak, proje 1.x'e geçtiğinde de artan sırayı korur.
    parts[0] += 1
    if any(part > 65535 for part in parts):
        raise ValueError("Store sürüm bileşenleri en çok 65535 olmalı (major + 1)")
    tree = ET.parse(template)
    identity = tree.getroot().find(f"{{{FOUNDATION}}}Identity")
    identity.set("Name", name)
    identity.set("Publisher", publisher)
    identity.set("Version", ".".join(map(str, parts)))
    tree.write(destination, encoding="utf-8", xml_declaration=True)


def main() -> None:
    import os

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("destination", type=Path)
    parser.add_argument("version")
    args = parser.parse_args()
    render_manifest(Path(__file__).with_name("AppxManifest.xml"), args.destination,
                    os.environ.get("MSIX_PACKAGE_NAME", ""),
                    os.environ.get("MSIX_PUBLISHER", ""), args.version)


if __name__ == "__main__":
    main()
