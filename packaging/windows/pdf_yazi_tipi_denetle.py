"""PDF'e gömülü yazı tiplerini denetle.

Kullanım: python pdf_yazi_tipi_denetle.py ÇIKTI.pdf [--amiri-sart]

Fontconfig ayarsız çalışınca (bkz. src/main.py, _set_native_env) metin
MingLiU gibi CJK yazı tiplerine düşer. Bu betik PDF'teki yazı tiplerini
basar; CJK yazı tipi varsa ya da --amiri-sart verilip Amiri yoksa 1 döner.
"""

import sys

from pypdf import PdfReader

CJK = ("mingliu", "pmingliu", "simsun", "nsimsun", "simhei", "msgothic",
       "ms gothic", "msmincho", "yugoth", "yu gothic", "yumin", "malgun",
       "gulim", "batang", "dfkai", "kaiu", "microsoftyahei", "jhenghei",
       "notosanscjk", "notoserifcjk")


def yazi_tipleri(yol):
    adlar = set()
    for sayfa in PdfReader(yol).pages:
        kaynak = sayfa.get("/Resources")
        if kaynak is None:
            continue
        fontlar = kaynak.get_object().get("/Font")
        if fontlar is None:
            continue
        for ref in fontlar.get_object().values():
            ad = str(ref.get_object().get("/BaseFont", ""))
            adlar.add(ad.lstrip("/").split("+", 1)[-1])
    return sorted(adlar)


def main(argv):
    yol = argv[1]
    adlar = yazi_tipleri(yol)
    print("PDF yazi tipleri:", ", ".join(adlar) or "(yok)")
    hata = 0
    cjk = [a for a in adlar
           if any(k in a.lower().replace("-", "") for k in CJK)]
    if cjk:
        print("HATA: CJK yazi tipi kullanilmis:", ", ".join(cjk))
        hata = 1
    if "--amiri-sart" in argv and not any("amiri" in a.lower() for a in adlar):
        print("HATA: Amiri PDF'e gomulmemis")
        hata = 1
    return hata


if __name__ == "__main__":
    sys.exit(main(sys.argv))
