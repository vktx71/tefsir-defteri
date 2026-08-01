"""Kodlama tespiti testleri (codex rapor bulgu 11)."""

from src.core.downloader import detect_encoding


class TestDetectEncoding:
    def test_utf8_turkish(self):
        raw = "Bakara sûresi: şükür, ığdır, çölde öğüt".encode("utf-8")
        assert detect_encoding(raw) == "utf-8"

    def test_windows_1254_not_confused_with_1256(self):
        raw = "Tefsir bölümü: şükür ve öğüt".encode("windows-1254")
        encoding = detect_encoding(raw)
        text = raw.decode(encoding)
        assert "şükür" in text
        assert "öğüt" in text

    def test_windows_1254_capital_i_dotted(self):
        raw = "İman ve İhlas".encode("windows-1254")
        encoding = detect_encoding(raw)
        assert "İman" in raw.decode(encoding)

    def test_ascii_falls_back_to_utf8(self):
        raw = b"plain ascii text only"
        assert detect_encoding(raw) == "utf-8"
