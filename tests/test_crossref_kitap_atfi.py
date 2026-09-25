"""Capraz referans taramasi kitap kunyesini ayet atfi saymamali.

Hata: Vahidi'nin et-Tefsiru'l-Basit dipnotlarinda gecen kitap atiflari
(انظر "الدر المنثور" 2/ 257) ayet referansi sayiliyordu; cilt numarasi ayet
numarasi olarak listeleniyordu.

Kullanicinin asil ihtiyaci: kitap atfi ile ayet atfini otomatik ayirmak
guvenilir degil, son karar elle verilir. Bu yuzden sezgisel eleme atfi
SILMEZ, yalnizca "supheli" isaretler; karar icin her atfa kararli bir
kimlik, sira numarasi ve genis baglam verilir.

Kapsam:
- Kose cift parantez [[...]] icindeki atif listede kalir, supheli isaretlenir.
- Tirnakli kitap adindan sonra gelen sayi supheli isaretlenir.
- Sayidan sonra cilt/sayfa ayraci (/) varsa supheli isaretlenir.
- Gercek ayet atiflari supheli isaretlenmez.
- Her atfin kararli kimligi, sira numarasi ve genis baglami vardir.
"""

import pytest

from src.core.crossref_detector import (
    CONTEXT_CHARS, SUSPECT_BOOK_TITLE, SUSPECT_FOOTNOTE,
    SUSPECT_VOLUME_PAGE, CrossRefDetector, book_citation_reason,
    footnote_spans, in_spans, make_ref_id,
)


@pytest.fixture
def detector():
    return CrossRefDetector.__new__(CrossRefDetector)


def sebepler(detector, metin, kw="انظر"):
    return [r["suspicion_reason"] for r in detector._find_refs(metin, kw)]


def ayetler(detector, metin, kw="انظر"):
    return [r["ref_ayah"] for r in detector._find_refs(metin, kw)]


class TestDipnot:

    def test_dipnot_araliklari_bulunur(self):
        metin = 'devam [[انظر "معاني الزجاج" 2/ 44]] son'
        (bas, bit), = footnote_spans(metin)
        assert metin[bas:bit].startswith("[[")
        assert metin[bas:bit].endswith("]]")

    def test_birden_fazla_dipnot_bulunur(self):
        assert len(footnote_spans("a [[bir]] b [[iki]] c")) == 2

    def test_dipnot_yoksa_aralik_yok(self):
        assert footnote_spans("انظر الآية 27") == []

    def test_aralik_icinde_konum_sinanir(self):
        assert in_spans(3, [(2, 5)]) is True
        assert in_spans(5, [(2, 5)]) is False

    def test_dipnottaki_atif_silinmez_supheli_isaretlenir(self, detector):
        metin = "[[انظر الآية 5]] devam"
        sonuc = detector._find_refs(metin, "انظر")
        assert len(sonuc) == 1, "dipnottaki atif listeden dusurulmemeli"
        assert sonuc[0]["ref_ayah"] == 5
        assert sonuc[0]["suspicion_reason"] == SUSPECT_FOOTNOTE

    def test_dipnot_disindaki_atif_temiz_kalir(self, detector):
        metin = "[[انظر الآية 5]] وكذلك انظر الآية 9"
        sonuc = detector._find_refs(metin, "انظر")
        assert [(r["ref_ayah"], r["suspicion_reason"]) for r in sonuc] == [
            (5, SUSPECT_FOOTNOTE), (9, "")
        ]


class TestKitapKunyesiIsaretleme:

    def test_tirnakli_kitap_adi_supheli(self, detector):
        metin = 'انظر "الدر المنثور" 2/ 257'
        assert ayetler(detector, metin) == [2]
        assert sebepler(detector, metin) == [SUSPECT_BOOK_TITLE]

    def test_cilt_sayfa_ayraci_supheli(self, detector):
        metin = "انظر تفسير الطبري 2/ 257"
        assert sebepler(detector, metin) == [SUSPECT_VOLUME_PAGE]

    def test_bosluklu_cilt_ayraci_da_supheli(self, detector):
        metin = "انظر الكشف والبيان 4 / 41"
        assert sebepler(detector, metin) == [SUSPECT_VOLUME_PAGE]

    def test_arapca_tirnakli_kitap_adi_supheli(self, detector):
        metin = "انظر «معاني القرآن» 3/ 12"
        assert sebepler(detector, metin) == [SUSPECT_BOOK_TITLE]

    def test_yardimci_islev_dogrudan(self):
        assert book_citation_reason(' "الدر المنثور" ', " 2/ 257") == \
            SUSPECT_BOOK_TITLE
        assert book_citation_reason(" الآية ", " من السورة") == ""
        assert book_citation_reason(" ", "/ 257") == SUSPECT_VOLUME_PAGE


class TestGercekAtiflarTemizKalir:

    def test_arapca_ayet_atfi_supheli_degil(self, detector):
        assert sebepler(detector, "انظر الآية 27") == [""]
        assert ayetler(detector, "انظر الآية 27") == [27]

    def test_turkce_atif_supheli_degil(self, detector):
        sonuc = detector._find_refs("bkz: Ayet: 12", "bkz:")
        assert [(r["ref_ayah"], r["suspicion_reason"]) for r in sonuc] == [
            (12, "")
        ]

    def test_turkce_noktali_atif_bulunur(self, detector):
        sonuc = detector._find_refs("bkz. 15", "bkz:")
        assert sonuc[0]["ref_ayah"] == 15

    def test_ayni_metinde_hem_kunye_hem_atif(self, detector):
        metin = 'انظر "الدر المنثور" 2/ 257 وكذلك انظر الآية 9'
        sonuc = detector._find_refs(metin, "انظر")
        assert [(r["ref_ayah"], bool(r["suspicion_reason"]))
                for r in sonuc] == [(2, True), (9, False)]


class TestBaglam:

    def test_baglam_snippetten_uzun(self, detector):
        metin = "ا" * 500 + " انظر الآية 27 " + "ب" * 500
        sonuc = detector._find_refs(metin, "انظر")[0]
        assert len(sonuc["context"]) > len(sonuc["snippet"])
        # Iki yandan CONTEXT_CHARS kadar alinir (ucta ... eklenir)
        assert len(sonuc["context"]) >= 2 * CONTEXT_CHARS

    def test_baglam_iki_yani_da_tasir(self, detector):
        metin = "onceki cumle burada. انظر الآية 27 sonraki cumle burada."
        baglam = detector._find_refs(metin, "انظر")[0]["context"]
        assert "onceki cumle" in baglam
        assert "sonraki cumle" in baglam


class TestKararliKimlik:

    def test_kimlik_bicimi(self):
        assert make_ref_id("001-001", 4, 28, 2, 1) == "001-001/4:28->2#1"

    def test_ayni_hedefe_ikinci_atif_ayri_kimlik(self):
        assert make_ref_id("001-001", 4, 28, 2, 1) != \
            make_ref_id("001-001", 4, 28, 2, 2)
