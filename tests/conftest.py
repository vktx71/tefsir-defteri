"""Butun testler icin ortam yalitimi.

Uygulama ayar, veri ve onbellek dizinlerini once XDG ortam
degiskenlerinden, yoksa ev dizininden cozer. Testlerin bir kismi
yalnizca HOME degiskenini gecici bir dizine tasiyordu; XDG_CONFIG_HOME
tanimli bir ortamda (GitHub kosucusu ve pek cok masaustu kurulumu boyle)
bu yetmiyor ve testler kullanicinin gercek ayar dosyasini okuyup
uzerine yaziyordu.

Sonuclari iki turlu: kullanicinin ayarlari bir test kosusuyla
silinebiliyor, ve bir testin yazdigi ayar sonraki testin okuduguna
karisip testleri sirasina gore kirilgan yapiyordu.

Buradaki fixture autouse'dur; her test kendi gecici ev dizininde ve
XDG degiskenleri temizlenmis halde kosar.
"""

from pathlib import Path

import pytest


# Uygulamanin okudugu butun taban dizin degiskenleri
XDG_DEGISKENLERI = (
    "XDG_CONFIG_HOME",
    "XDG_DATA_HOME",
    "XDG_CACHE_HOME",
    "XDG_STATE_HOME",
    "XDG_RUNTIME_DIR",
)


@pytest.fixture(autouse=True)
def yalitilmis_ortam(tmp_path_factory, monkeypatch):
    """Her testi kendi gecici ev dizinine hapset.

    Testin kendi icinde HOME'u baska bir yere tasimasi serbesttir;
    onemli olan gercek ev dizinine hicbir kosulda dusulmemesi.
    """
    ev = tmp_path_factory.mktemp("ev")

    monkeypatch.setenv("HOME", str(ev))
    # Windows'ta Path.home() bu degiskene bakar
    monkeypatch.setenv("USERPROFILE", str(ev))

    for ad in XDG_DEGISKENLERI:
        monkeypatch.delenv(ad, raising=False)

    # Windows'ta uygulama ev dizinine degil APPDATA, LOCALAPPDATA ve kayit
    # defterindeki Belgeler yoluna bakar; Linux'ta da onceden tanimli
    # XDG_DOCUMENTS_DIR gercek belgeler dizinine yoneltir. Ucu de gecici
    # profilin altina alinir (Belgeler yolu ortam degiskeniyle kayit
    # defterinden once cozulur).
    monkeypatch.setenv("APPDATA", str(ev / "AppData" / "Roaming"))
    monkeypatch.setenv("LOCALAPPDATA", str(ev / "AppData" / "Local"))
    monkeypatch.setenv("XDG_DOCUMENTS_DIR", str(ev / "Belgeler"))
    # Windows'ta SHGetFolderPathA (fontconfig'in fonts.conf'u acarken
    # cagirdigi) yonlendirilen klasor yoksa duser; klasorler var olmali.
    for alt in (("AppData", "Roaming"), ("AppData", "Local"), ("Belgeler",)):
        ev.joinpath(*alt).mkdir(parents=True, exist_ok=True)

    return ev

