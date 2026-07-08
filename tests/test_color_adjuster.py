"""Koyu tema renk filtresi (color_adjuster) testleri."""

import re
import colorsys

import pytest

from src.utils.color_adjuster import adjust_html_colors


def _hex_lightness(hex_color: str) -> float:
    """#rrggbb değerinin HSL lightness bileşenini döndür."""
    hex_str = hex_color.lstrip('#')
    r = int(hex_str[0:2], 16) / 255
    g = int(hex_str[2:4], 16) / 255
    b = int(hex_str[4:6], 16) / 255
    _, l, _ = colorsys.rgb_to_hls(r, g, b)
    return l


def _first_hex(html: str) -> str:
    m = re.search(r'#[0-9a-fA-F]{6}', html)
    assert m, f"Çıktıda hex renk yok: {html}"
    return m.group(0)


class TestYaziRenkleri:
    def test_siyah_yazi_acilir(self):
        out = adjust_html_colors(
            '<p style="color:#000000">metin</p>', min_lightness=0.65)
        assert _hex_lightness(_first_hex(out)) >= 0.65

    def test_beyaz_yazi_degismez(self):
        out = adjust_html_colors(
            '<p style="color:#ffffff">metin</p>', min_lightness=0.65)
        assert _first_hex(out).lower() == '#ffffff'

    def test_isimli_renk_acilir(self):
        out = adjust_html_colors(
            '<p style="color:black">metin</p>', min_lightness=0.65)
        assert _hex_lightness(_first_hex(out)) >= 0.65

    def test_font_color_ozelligi(self):
        out = adjust_html_colors(
            '<font color="darkblue">metin</font>', min_lightness=0.65)
        assert _hex_lightness(_first_hex(out)) >= 0.65

    def test_rgba_alfa_korunur(self):
        out = adjust_html_colors(
            '<p style="color:rgba(0,0,0,0.5)">metin</p>', min_lightness=0.65)
        assert 'rgba(' in out and ',0.5)' in out


class TestArkaPlanRenkleri:
    def test_beyaz_arkaplan_koyulasir(self):
        out = adjust_html_colors(
            '<p style="background-color:#ffffff">metin</p>',
            min_lightness=0.65, max_bg_lightness=0.25)
        assert _hex_lightness(_first_hex(out)) <= 0.26

    def test_koyu_arkaplan_koyu_kalir(self):
        out = adjust_html_colors(
            '<p style="background-color:#101010">metin</p>',
            min_lightness=0.65, max_bg_lightness=0.25)
        assert _hex_lightness(_first_hex(out)) <= 0.26

    def test_isimli_arkaplan_koyulasir(self):
        out = adjust_html_colors(
            '<p style="background-color:white">metin</p>',
            min_lightness=0.65, max_bg_lightness=0.25)
        assert _hex_lightness(_first_hex(out)) <= 0.26

    def test_background_shorthand(self):
        out = adjust_html_colors(
            '<p style="background:yellow">metin</p>',
            min_lightness=0.65, max_bg_lightness=0.25)
        assert _hex_lightness(_first_hex(out)) <= 0.26

    def test_bgcolor_ozelligi_koyulasir(self):
        out = adjust_html_colors(
            '<table bgcolor="white"><tr><td>metin</td></tr></table>',
            min_lightness=0.65, max_bg_lightness=0.25)
        assert _hex_lightness(_first_hex(out)) <= 0.26

    def test_acik_zemin_koyu_yazi_kontrasti(self):
        """Asıl senaryo: açık zemin + koyu yazı → yazı açık, zemin koyu."""
        out = adjust_html_colors(
            '<p style="background-color:#f5f5dc; color:#333333">m</p>',
            min_lightness=0.65, max_bg_lightness=0.25)
        hexes = re.findall(r'#[0-9a-fA-F]{6}', out)
        assert len(hexes) == 2
        bg_l = _hex_lightness(hexes[0])
        fg_l = _hex_lightness(hexes[1])
        assert bg_l <= 0.26 and fg_l >= 0.65


class TestStyleBlogu:
    def test_style_blogu_islenir(self):
        html = ('<style>p { color: #000; background-color: #fff; }</style>'
                '<p>metin</p>')
        out = adjust_html_colors(html, min_lightness=0.65,
                                 max_bg_lightness=0.25)
        hexes = re.findall(r'#[0-9a-fA-F]{6}', out)
        assert _hex_lightness(hexes[0]) >= 0.65
        assert _hex_lightness(hexes[1]) <= 0.26

    def test_hover_secicisi_bozulmaz(self):
        html = '<style>a:hover { color: #000; }</style><p>m</p>'
        out = adjust_html_colors(html, min_lightness=0.65)
        assert 'a:hover' in out

    def test_font_family_dokunulmaz(self):
        html = '<p style="font-family:Tahoma, serif">metin</p>'
        out = adjust_html_colors(html, min_lightness=0.65)
        assert 'Tahoma, serif' in out


class TestKenarDurumlari:
    def test_bos_girdi(self):
        assert adjust_html_colors('', min_lightness=0.65) == ''

    def test_renk_icermeyen_html(self):
        html = '<p>düz metin</p>'
        out = adjust_html_colors(html, min_lightness=0.65)
        assert 'düz metin' in out

    def test_min_sifir_dokunmaz(self):
        html = '<p style="color:#000">m</p>'
        assert adjust_html_colors(html, min_lightness=0) == html
