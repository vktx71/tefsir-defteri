"""Kaynak bazında paralel indirme testleri."""

import threading
import time

from src.core.downloader import DownloadManager


class FakeCache:
    """is_cached hep False dönen sahte önbellek."""

    def is_cached(self, *args, **kwargs):
        return False


def make_items(source_ids, per_source=3):
    items = []
    for sid in source_ids:
        for ayah in range(1, per_source + 1):
            items.append({
                "source_id": sid, "tefsir_id": "1",
                "surah": 1, "ayah": ayah,
                "tafsir_name": f"Tefsir {sid}"
            })
    return items


def test_kaynaklar_paralel_calisir():
    """İki kaynak eş zamanlı iner; toplam süre sıralıdan kısa olur."""
    dm = DownloadManager(FakeCache(), {"001": {}, "002": {}})
    dm.delay_range = (0.0, 0.0)

    threads_used = {}
    lock = threading.Lock()

    def fake_download(source_id, tefsir_id, surah, ayah, **kwargs):
        time.sleep(0.1)
        with lock:
            threads_used.setdefault(
                source_id, set()
            ).add(threading.current_thread().name)
        return "<html>icerik</html>"

    dm.download_ayah = fake_download

    start = time.monotonic()
    stats = dm.download_with_progress(make_items(["001", "002"]))
    elapsed = time.monotonic() - start

    assert stats["downloaded"] == 6
    assert stats["errors"] == 0
    # Sıralı olsaydı en az 0.6s sürerdi; paralelde ~0.3s beklenir
    assert elapsed < 0.5
    # Her kaynak tek thread'de sıralı işlendi
    assert len(threads_used["001"]) == 1
    assert len(threads_used["002"]) == 1
    assert threads_used["001"] != threads_used["002"]


def test_kaynak_ici_sira_korunur():
    """Bir kaynağın ayetleri sıralı iner (bot algısına karşı)."""
    dm = DownloadManager(FakeCache(), {"001": {}})
    dm.delay_range = (0.0, 0.0)
    order = []

    def fake_download(source_id, tefsir_id, surah, ayah, **kwargs):
        order.append(ayah)
        return "x"

    dm.download_ayah = fake_download
    dm.download_with_progress(make_items(["001"], per_source=5))
    assert order == [1, 2, 3, 4, 5]


def test_hata_sayilari_ve_progress():
    """Hatalar sayılır, progress geri çağrısı her öğede çağrılır."""
    dm = DownloadManager(FakeCache(), {"001": {}, "002": {}})
    dm.delay_range = (0.0, 0.0)

    def fake_download(source_id, tefsir_id, surah, ayah, **kwargs):
        return None if source_id == "002" else "x"

    dm.download_ayah = fake_download
    calls = []

    def progress(cached, downloaded, remaining, item):
        if item:
            calls.append(remaining)

    stats = dm.download_with_progress(
        make_items(["001", "002"], per_source=2), progress
    )
    assert stats["downloaded"] == 2
    assert stats["errors"] == 2
    assert len(calls) == 4
    assert min(calls) == 0


def test_get_source_delay():
    """Kaynağa özgü bekleme varsa o, yoksa varsayılan kullanılır."""
    dm = DownloadManager(
        FakeCache(), {"001": {"request_delay": [1.0, 2.0]}, "002": {}}
    )
    assert dm.get_source_delay("001") == (1.0, 2.0)
    assert dm.get_source_delay("002") == dm.delay_range
    assert dm.get_source_delay("999") == dm.delay_range


def test_iptal_indirmeyi_durdurur():
    """cancel_check True dönünce yeni indirme başlamaz."""
    dm = DownloadManager(FakeCache(), {"001": {}})
    dm.delay_range = (0.0, 0.0)
    count = {"n": 0}

    def fake_download(source_id, tefsir_id, surah, ayah, **kwargs):
        count["n"] += 1
        return "x"

    dm.download_ayah = fake_download
    dm.download_with_progress(
        make_items(["001"], per_source=10),
        cancel_check=lambda: count["n"] >= 3
    )
    assert count["n"] <= 4
