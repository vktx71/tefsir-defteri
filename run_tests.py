#!/usr/bin/env python3
"""
Tefsir Dizini - Bağımsız Test Çalıştırıcı
Pytest olmadan da çalışabilir
"""

import sys
import os
from pathlib import Path
from datetime import datetime

# Add src to path
sys.path.insert(0, str(Path(__file__).parent))

class TestRunner:
    """Basit test çalıştırıcı."""
    
    def __init__(self):
        self.passed = 0
        self.failed = 0
        self.errors = []
        self.start_time = datetime.now()
    
    def report(self, test_name: str, result: bool, message: str = ""):
        """Test sonucunu kaydet."""
        if result:
            self.passed += 1
            print(f"✓ {test_name}")
        else:
            self.failed += 1
            self.errors.append((test_name, message))
            print(f"✗ {test_name}: {message}")
    
    def print_summary(self):
        """Özet yazdır."""
        duration = (datetime.now() - self.start_time).total_seconds()
        total = self.passed + self.failed
        
        print("\n" + "="*60)
        print("TEST ÖZETİ")
        print("="*60)
        print(f"Toplam testler: {total}")
        print(f"Başarılı: {self.passed}")
        print(f"Başarısız: {self.failed}")
        print(f"Süre: {duration:.2f}s")
        
        if self.errors:
            print("\n✗ BAŞARISIZ TESTLER:")
            for test_name, message in self.errors:
                print(f"  - {test_name}: {message}")
        else:
            print("\n✓ TÜM TESTLER BAŞARILI!")
        
        return self.failed == 0


def test_project_structure():
    """Proje yapısını test et."""
    runner = TestRunner()
    
    print("\n" + "="*60)
    print("PROJE YAPISI TESTLERİ")
    print("="*60)
    
    base_path = Path(__file__).parent
    
    # Kritik klasörler
    folders = [
        "src", "src/core", "src/cli", "src/gui", "src/utils",
        "src/exporters", "src/i18n", "src/sources",
        "tests", "config", "resources"
    ]
    
    for folder in folders:
        path = base_path / folder
        runner.report(f"Klasör: {folder}", path.exists(), f"Bulunamadı: {path}")
    
    return runner


def test_core_imports():
    """Temel modülleri import et."""
    runner = TestRunner()
    
    print("\n" + "="*60)
    print("MODÜL İMPORT TESTLERİ")
    print("="*60)
    
    modules = [
        ("src.core.project", "Project"),
        ("src.core.cache", "CacheManager"),
        ("src.cli", "create_parser"),
        ("src.utils.file_utils", "load_json"),
        ("src.utils.html_processor", "wrap_arabic_text"),
        ("src.utils.text_utils", "normalize_text"),
    ]
    
    for module_name, attribute in modules:
        try:
            module = __import__(module_name, fromlist=[attribute])
            obj = getattr(module, attribute)
            runner.report(f"Import: {module_name}.{attribute}", obj is not None)
        except Exception as e:
            runner.report(f"Import: {module_name}.{attribute}", False, str(e))
    
    return runner


def test_cache_manager():
    """CacheManager fonksiyonelliğini test et."""
    runner = TestRunner()
    
    print("\n" + "="*60)
    print("CACHE MANAGER TESTLERİ")
    print("="*60)
    
    try:
        import tempfile
        from pathlib import Path
        from src.core.cache import CacheManager
        
        with tempfile.TemporaryDirectory() as tmpdir:
            cache_dir = Path(tmpdir)
            cm = CacheManager(cache_dir=cache_dir)
            
            # Test 1: Cache yönetimi
            content = "<p>Test Tefsir</p>"
            cm.save_to_cache("source1", 1, "tafsir001", 1, content)
            retrieved = cm.get_cached_content("source1", 1, "tafsir001", 1)
            runner.report("Cache: Kaydet ve al", retrieved == content, 
                         f"Expected: {content}, Got: {retrieved}")
            
            # Test 2: Cache kontrol
            is_cached = cm.is_cached("source1", 1, "tafsir001", 1)
            runner.report("Cache: Var mı kontrolü", is_cached, "Not found in cache")
            
            # Test 3: Nonexistent
            nonexistent = cm.get_cached_content("notfound", 1, "tafsir", 1)
            runner.report("Cache: Nonexistent handling", nonexistent is None, 
                         "Should return None")
            
            # Test 4: Not found marker
            cm.save_not_found("source1", 2, "tafsir001", 1)
            is_not_found = cm.is_not_found("source1", 2, "tafsir001", 1)
            runner.report("Cache: Not found marker", is_not_found, 
                         "Marker not detected")
            
            # Test 5: Cache size
            size = cm.get_cache_size()
            runner.report("Cache: Size calculation", size > 0, 
                         f"Size should be > 0, got {size}")
            
            # Test 6: Cache count
            count = cm.get_cached_count()
            runner.report("Cache: Item count", count >= 2, 
                         f"Should have at least 2 items, got {count}")
            
    except Exception as e:
        runner.report("Cache Manager Suite", False, str(e))
    
    return runner


def test_file_utils():
    """Dosya işlemleri testleri."""
    runner = TestRunner()
    
    print("\n" + "="*60)
    print("DOSYA İŞLEMLERİ TESTLERİ")
    print("="*60)
    
    try:
        import tempfile
        from pathlib import Path
        import json
        from src.utils.file_utils import load_json, save_json
        
        with tempfile.TemporaryDirectory() as tmpdir:
            # Test 1: JSON kaydetme ve yükleme
            test_data = {
                "name": "Test",
                "items": [1, 2, 3],
                "unicode": "الحمد لله"
            }
            json_path = Path(tmpdir) / "test.json"
            save_json(json_path, test_data)
            
            runner.report("Dosya: JSON kaydet", json_path.exists(), 
                         "Dosya oluşturulamadı")
            
            loaded = load_json(json_path)
            runner.report("Dosya: JSON yükle", loaded == test_data, 
                         f"Veri eşleşmedi")
            
            # Test 2: Unicode işleme
            runner.report("Dosya: Unicode korundu", 
                         loaded.get("unicode") == "الحمد لله",
                         "Arapça metin kaybedildi")
            
            # Test 3: Nested directories
            nested_path = Path(tmpdir) / "a" / "b" / "c" / "test.json"
            save_json(nested_path, {"test": "nested"})
            runner.report("Dosya: İçiçe dizinler", nested_path.exists(),
                         "Nested path not created")
            
    except Exception as e:
        runner.report("File Utils Suite", False, str(e))
    
    return runner


def test_html_processing():
    """HTML işleme testleri."""
    runner = TestRunner()
    
    print("\n" + "="*60)
    print("HTML İŞLEME TESTLERİ")
    print("="*60)
    
    try:
        from src.utils.html_processor import (
            wrap_arabic_text,
            sanitize_html_for_epub,
            split_large_html
        )
        
        # Test 1: Arapça metni sarma
        html_with_arabic = '<p>Metin بسم الله</p>'
        result = wrap_arabic_text(html_with_arabic)
        runner.report("HTML: Arapça sarma", 'rtl' in result.lower() or 'ar' in result.lower(),
                     "RTL/Arabic not detected")
        
        # Test 2: HTML sanitizasyonu
        dirty_html = '<p id="main" align="center"><font color="red">Text</font></p>'
        clean = sanitize_html_for_epub(dirty_html)
        runner.report("HTML: Font etiketini kaldır", '<font' not in clean,
                     "Font tag still present")
        runner.report("HTML: ID niteliğini kaldır", 'id=' not in clean,
                     "ID attribute still present")
        
        # Test 3: Boşluk işleme
        runner.report("HTML: Boş string", sanitize_html_for_epub("") == "",
                     "Empty string handling failed")
        
        # Test 4: Bölüntüleme
        small_html = "<p>Kısacık metin</p>"
        parts = split_large_html(small_html)
        runner.report("HTML: Küçük HTML bölüntüsü", len(parts) == 1,
                     f"Should not split, got {len(parts)} parts")
        
        # Test 5: Büyük HTML
        large_html = "<p>" + "X" * 5000 + "</p>"
        large_parts = split_large_html(large_html, max_chars=1000)
        runner.report("HTML: Büyük HTML bölüntüsü", len(large_parts) > 1,
                     "Should split large HTML")
        
    except Exception as e:
        runner.report("HTML Processing Suite", False, str(e))
    
    return runner


def test_cli_parser():
    """CLI parser testleri."""
    runner = TestRunner()
    
    print("\n" + "="*60)
    print("CLI PARSER TESTLERİ")
    print("="*60)
    
    try:
        from src.cli import create_parser
        
        parser = create_parser()
        
        # Test 1: Parser oluşturma
        runner.report("CLI: Parser oluşturma", parser is not None,
                     "Parser creation failed")
        
        # Test 2: Temel bayraklar
        args = parser.parse_args(["--cli"])
        runner.report("CLI: --cli bayrağı", args.cli is True,
                     "CLI flag not recognized")
        
        # Test 3: Yeni proje komutu
        try:
            args = parser.parse_args([
                "new",
                "--name", "Test Proje",
                "--surah", "1",
                "--ayahs", "1-5",
                "--tafsirs", "001-001"
            ])
            runner.report("CLI: Yeni proje komutu", args.command == "new",
                         "New command not parsed")
        except:
            runner.report("CLI: Yeni proje komutu", False,
                         "Failed to parse new command")
        
    except Exception as e:
        runner.report("CLI Parser Suite", False, str(e))
    
    return runner


def test_project_management():
    """Proje yönetimi testleri."""
    runner = TestRunner()
    
    print("\n" + "="*60)
    print("PROJE YÖNETİMİ TESTLERİ")
    print("="*60)
    
    try:
        import tempfile
        from pathlib import Path
        from src.core.project import Project
        
        with tempfile.TemporaryDirectory() as tmpdir:
            # Test 1: Proje oluşturma
            project = Project()
            tdp_path = project.create(
                name="Test Projesi",
                description="Test açıklaması",
                project_dir=Path(tmpdir)
            )
            
            runner.report("Proje: Oluşturma", project.is_open,
                         "Project not opened after creation")
            runner.report("Proje: TDP dosyası", tdp_path.exists(),
                         "TDP file not created")
            
            # Test 2: Proje adı
            runner.report("Proje: Ad bilgisi", project.name == "Test Projesi",
                         f"Expected 'Test Projesi', got '{project.name}'")
            
            # Test 3: Proje dizini
            runner.report("Proje: Dizin yapısı", project.project_dir.exists(),
                         "Project directory not created")
            
            # Test 4: Export dizini
            exports_dir = project.project_dir / "exports"
            runner.report("Proje: Export dizini", exports_dir.exists(),
                         "Exports directory not created")
            
            # Test 5: Proje kaydedilmesi
            try:
                project.save()
                runner.report("Proje: Kaydetme", True)
            except Exception as e:
                runner.report("Proje: Kaydetme", False, str(e))
            
            # Test 6: Proje açma
            project2 = Project()
            try:
                project2.open(tdp_path)
                runner.report("Proje: Açma", project2.is_open and project2.name == "Test Projesi",
                             "Failed to reopen project")
            except Exception as e:
                runner.report("Proje: Açma", False, str(e))
            
    except Exception as e:
        runner.report("Project Management Suite", False, str(e))
    
    return runner


def main():
    """Ana test fonksiyonu."""
    print("╔" + "="*58 + "╗")
    print("║" + " "*11 + "Tefsir Dizini - Kapsamlı Test Paketi" + " "*10 + "║")
    print("║" + " "*58 + "║")
    print("║" + f" Başlama Zamanı: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}" + " "*17 + "║")
    print("╚" + "="*58 + "╝")
    
    all_runners = [
        test_project_structure(),
        test_core_imports(),
        test_cache_manager(),
        test_file_utils(),
        test_html_processing(),
        test_cli_parser(),
        test_project_management(),
    ]
    
    # Özet
    total_passed = sum(r.passed for r in all_runners)
    total_failed = sum(r.failed for r in all_runners)
    total_tests = total_passed + total_failed
    
    print("\n" + "="*60)
    print("GENEL ÖZET")
    print("="*60)
    print(f"Toplam Test Suitleri: {len(all_runners)}")
    print(f"Toplam Testler: {total_tests}")
    print(f"✓ Başarılı: {total_passed}")
    print(f"✗ Başarısız: {total_failed}")
    
    if total_failed == 0:
        print("\n✓ TÜM TESTLER BAŞARILI! 🎉")
        return 0
    else:
        print(f"\n✗ {total_failed} TEST BAŞARISIZ OLDU")
        return 1


if __name__ == "__main__":
    exit_code = main()
    sys.exit(exit_code)
