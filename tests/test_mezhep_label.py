"""mezhep_label yardımcısı testleri."""

import unittest

from src.utils.text_utils import mezhep_label


class TestMezhepLabel(unittest.TestCase):

    def test_ehli_sunnet_sade_gosterim(self):
        info = {"itikad": "Maturidi", "amel": "Hanefi"}
        self.assertEqual(mezhep_label(info), "Maturidi, Hanefi")

    def test_ehli_sunnet_disi_acikca_belirtilir(self):
        # İbn Teymiyye: amelde Hanbeli ama itikadda Maturidi/Eş'ari değil
        info = {"itikad": "Selefi", "amel": "Hanbeli"}
        self.assertEqual(
            mezhep_label(info),
            "itikadda Selefi - Ehl-i Sünnet dışı, amelde Hanbeli"
        )

    def test_ehli_sunnet_disi_amel_bos(self):
        info = {"itikad": "Mutezile", "amel": ""}
        self.assertEqual(
            mezhep_label(info), "itikadda Mutezile - Ehl-i Sünnet dışı"
        )

    def test_sadece_amel(self):
        info = {"itikad": "", "amel": "Şafii"}
        self.assertEqual(mezhep_label(info), "Şafii")

    def test_bos_alanlar(self):
        self.assertEqual(mezhep_label({}), "")
        self.assertEqual(mezhep_label({"itikad": "", "amel": ""}), "")


if __name__ == "__main__":
    unittest.main()
