"""CLI'da atiflari elle secerek ekleme.

Kitap atfi, hadis numarasi ve ayet atfi otomatik ayrilamadigindan son
karar kullanicidadir. Arayuzde atfin gectigi yer gosterilip tek tek
eklenir; CLI de ayni islemi yapabilmelidir.

Kapsam:
- Her atfin kararli kimligi, sira numarasi ve genis baglami olur.
- --json ciktisi bu alanlarin hepsini tasir, supheliler de listede kalir.
- --apply --only yalniz secilenleri ekler.
- --only araligi, kimlik ve karisik liste kabul eder; tanimsiz deger
  hata verir.
- Eklenen ayet yalniz referans veren tefsirde listelenir (arayuzle ayni).
- --only verilmezse supheli atiflar eklenmez ama listeden de silinmez.
"""

import json

import pytest

from src import cli
from src.core.cache import CacheManager
from src.core.project import Project

KAYNAK = "900"
TEFSIR_A = "900-001"
TEFSIR_B = "900-002"

SOURCES = {
    KAYNAK: {"id": KAYNAK, "name": "Deneme Kaynagi",
             "cross_ref_keyword": "bkz:"}
}
TEFSIRS = {
    TEFSIR_A: {"id": TEFSIR_A, "source_id": KAYNAK,
               "source_tefsir_id": "001", "name": "Deneme Tefsiri A"},
    TEFSIR_B: {"id": TEFSIR_B, "source_id": KAYNAK,
               "source_tefsir_id": "002", "name": "Deneme Tefsiri B"},
}

# Uc atif: 4 (temiz), 7 (temiz), 2 (kitap kunyesi, supheli)
ICERIK_A = (
    "<html><body>"
    "Bu ayetin izahi icin bkz: Ayet 4 denilmistir. "
    'Ayrica bkz: "ed-Durrul Mensur" 2/ 257 kaydina bakiniz. '
    "Konunun devami icin bkz: Ayet 7 bolumunde anlatildi."
    "</body></html>"
)
# Ikinci tefsir 9'a ve (A ile ayni hedef olan) 4'e atif verir
ICERIK_B = (
    "<html><body>Izah icin bkz: Ayet 9 denildi. "
    "Bir de bkz: Ayet 4 kaydina bakiniz.</body></html>"
)


@pytest.fixture
def ortam(tmp_path, monkeypatch, capsys):
    """Iki tefsirli, tek ayetli proje ve onbellegi kur."""
    cache = CacheManager(tmp_path / "onbellek")
    for tefsir_no, icerik in (("001", ICERIK_A), ("002", ICERIK_B)):
        yol = cache.get_cache_path(KAYNAK, 4, tefsir_no, 28)
        yol.parent.mkdir(parents=True, exist_ok=True)
        yol.write_text(icerik, encoding="utf-8")

    project = Project()
    project.create(
        "Deneme", "", tmp_path / "proje",
        ayahs=[{"surah": 4, "ayah": 28}],
        tafsirs=[TEFSIR_A, TEFSIR_B],
    )

    monkeypatch.setattr(cli, "get_configs", lambda: (SOURCES, TEFSIRS, []))
    monkeypatch.setattr(cli, "get_cache", lambda: cache)
    monkeypatch.setattr(cli, "open_project", lambda arg: project)
    # Indirme denemesi ag istegi yapmasin
    monkeypatch.setattr(cli, "download_items", lambda *a, **k: None)
    capsys.readouterr()
    return project


def kosu(*ek_argumanlar):
    """crossref komutunu ayristirip calistir."""
    parser = cli.create_parser()
    args = parser.parse_args(
        ["crossref", "--project", "x.tdp", "--no-download", *ek_argumanlar]
    )
    cli.cmd_crossref(args)


def json_ciktisi(capsys):
    return json.loads(capsys.readouterr().out)


class TestJsonCiktisi:

    def test_supheli_atif_listede_kalir(self, ortam, capsys):
        kosu("--json")
        kayitlar = json_ciktisi(capsys)
        hedefler = sorted(k["ref_ayah"] for k in kayitlar)
        assert hedefler == [2, 4, 4, 7, 9], "sezgisel eleme atfi silmemeli"

    def test_supheli_isaretlenir_sebebi_yazilir(self, ortam, capsys):
        kosu("--json")
        kayitlar = {k["ref_ayah"]: k for k in json_ciktisi(capsys)}
        assert kayitlar[2]["suspicious"] is True
        assert kayitlar[2]["suspicion_reason"] == "kitap_adi"
        assert kayitlar[2]["suspicion_note"]
        assert kayitlar[4]["suspicious"] is False
        assert kayitlar[7]["suspicious"] is False

    def test_her_atfin_numarasi_ve_kimligi_var(self, ortam, capsys):
        kosu("--json")
        kayitlar = json_ciktisi(capsys)
        assert [k["no"] for k in kayitlar] == [1, 2, 3, 4, 5]
        kimlikler = [k["id"] for k in kayitlar]
        assert len(set(kimlikler)) == 5
        assert "900-001/4:28->4#1" in kimlikler

    def test_kimlik_kosular_arasinda_degismez(self, ortam, capsys):
        kosu("--json")
        birinci = {k["ref_ayah"]: k["id"] for k in json_ciktisi(capsys)}
        kosu("--json")
        ikinci = {k["ref_ayah"]: k["id"] for k in json_ciktisi(capsys)}
        assert birinci == ikinci

    def test_baglam_snippetten_genis(self, ortam, capsys):
        kayitlar = None
        kosu("--json")
        kayitlar = json_ciktisi(capsys)
        for k in kayitlar:
            assert k["context"]
            assert len(k["context"]) >= len(k["snippet"])
        # Baglam atfin iki yanindan cumlenin tamamini tasimali
        dort = next(k for k in kayitlar if k["ref_ayah"] == 4)
        assert "Bu ayetin izahi" in dort["context"]
        assert "ed-Durrul Mensur" in dort["context"]


class TestSecmeliEkleme:

    def test_only_yalniz_secileni_ekler(self, ortam, capsys):
        kosu("--json")
        kayitlar = {k["ref_ayah"]: k["no"] for k in json_ciktisi(capsys)}
        kosu("--apply", "--only", str(kayitlar[7]))
        eklenen = {(a["surah"], a["ayah"]) for a in ortam.data["ayahs"]}
        assert (4, 7) in eklenen
        assert (4, 4) not in eklenen
        assert (4, 9) not in eklenen

    def test_only_kimlikle_de_calisir(self, ortam):
        kosu("--apply", "--only", "900-001/4:28->4#1")
        eklenen = {(a["surah"], a["ayah"]) for a in ortam.data["ayahs"]}
        assert (4, 4) in eklenen
        assert (4, 7) not in eklenen

    def test_only_araligi_kabul_edilir(self, ortam, capsys):
        kosu("--json")
        kayitlar = {k["ref_ayah"]: k["no"] for k in json_ciktisi(capsys)}
        bas, son = sorted((kayitlar[4], kayitlar[7]))
        kosu("--apply", "--only", f"{bas}-{son}")
        eklenen = {a["ayah"] for a in ortam.data["ayahs"]}
        assert {4, 7} <= eklenen

    def test_supheli_atif_only_ile_eklenebilir(self, ortam, capsys):
        kosu("--json")
        kayitlar = {k["ref_ayah"]: k["no"] for k in json_ciktisi(capsys)}
        kosu("--apply", "--only", str(kayitlar[2]))
        assert 2 in {a["ayah"] for a in ortam.data["ayahs"]}

    def test_tanimsiz_only_hata_verir(self, ortam):
        with pytest.raises(SystemExit):
            kosu("--apply", "--only", "999")
        with pytest.raises(SystemExit):
            kosu("--apply", "--only", "abc")

    def test_eklenen_ayet_yalniz_referans_veren_tefsirde(self, ortam):
        """Arayuzdeki 'show_only_in' davranisinin CLI karsiligi."""
        kosu("--apply", "--only", "900-002/4:28->9#1")
        assert ortam.is_ignored(TEFSIR_A, 4, 9) is True
        assert ortam.is_ignored(TEFSIR_B, 4, 9) is False

    def test_ikinci_kosu_onceki_tefsiri_kaybetmez(self, ortam):
        """Ayni ayete iki tefsir atif veriyorsa ikisi de gorunur kalmali.

        Kullanici atiflari tek tek ekledigi icin ayni hedef ayet birden
        cok kosuda islenebilir; ikinci kosu birinciyi bastirmamali.
        """
        kosu("--apply", "--only", "900-001/4:28->4#1")
        assert ortam.is_ignored(TEFSIR_A, 4, 4) is False
        assert ortam.is_ignored(TEFSIR_B, 4, 4) is True

        kosu("--apply", "--only", "900-002/4:28->4#1")
        assert ortam.is_ignored(TEFSIR_A, 4, 4) is False
        assert ortam.is_ignored(TEFSIR_B, 4, 4) is False


class TestSupheliyiElemek:

    def test_only_verilmezse_supheli_eklenmez(self, ortam, capsys):
        kosu("--apply")
        eklenen = {a["ayah"] for a in ortam.data["ayahs"]}
        assert {4, 7, 9} <= eklenen
        assert 2 not in eklenen, "şüpheli atıf elle seçilmeden eklenmemeli"

    def test_atlanan_supheli_kullaniciya_bildirilir(self, ortam, capsys):
        kosu("--apply")
        cikti = capsys.readouterr().out
        assert "şüpheli" in cikti
        assert "--only" in cikti
