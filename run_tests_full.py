#!/usr/bin/env python3
"""
Tefsir Dizini - Geliştirilmiş Test Çalıştırıcı
Full Test Report ve Recommendations ile
"""

import sys
import os
from pathlib import Path
from datetime import datetime
import json

# Add src to path
sys.path.insert(0, str(Path(__file__).parent))

class TestResult:
    """Test sonucu."""
    def __init__(self, name, passed, message=""):
        self.name = name
        self.passed = passed
        self.message = message
    
    def __repr__(self):
        icon = "✓" if self.passed else "✗"
        return f"{icon} {self.name}" + (f": {self.message}" if self.message else "")


class TestSuite:
    """Test suite."""
    def __init__(self, name):
        self.name = name
        self.results = []
        self.start_time = None
        self.end_time = None
    
    def add_result(self, result):
        self.results.append(result)
    
    def get_stats(self):
        total = len(self.results)
        passed = sum(1 for r in self.results if r.passed)
        failed = total - passed
        return {"total": total, "passed": passed, "failed": failed}
    
    def print_results(self):
        print(f"\n{'='*60}")
        print(f"{self.name}")
        print(f"{'='*60}")
        for result in self.results:
            icon = "✓" if result.passed else "✗"
            print(f"  {icon} {result.name}" + (f" - {result.message}" if result.message else ""))
    
    def get_success_rate(self):
        stats = self.get_stats()
        if stats["total"] == 0:
            return 100
        return (stats["passed"] / stats["total"]) * 100


class TestReporter:
    """Test raporu oluşturucu."""
    
    def __init__(self):
        self.suites = []
        self.global_start = datetime.now()
    
    def add_suite(self, suite):
        self.suites.append(suite)
    
    def generate_report(self):
        """Rapor oluştur."""
        total_tests = sum(len(s.results) for s in self.suites)
        total_passed = sum(s.get_stats()["passed"] for s in self.suites)
        total_failed = total_tests - total_passed
        duration = (datetime.now() - self.global_start).total_seconds()
        
        report = {
            "timestamp": datetime.now().isoformat(),
            "duration_seconds": duration,
            "total_tests": total_tests,
            "passed": total_passed,
            "failed": total_failed,
            "success_rate": (total_passed / total_tests * 100) if total_tests > 0 else 0,
            "suites": []
        }
        
        for suite in self.suites:
            stats = suite.get_stats()
            suite_report = {
                "name": suite.name,
                "total": stats["total"],
                "passed": stats["passed"],
                "failed": stats["failed"],
                "success_rate": suite.get_success_rate(),
                "results": [
                    {
                        "name": r.name,
                        "passed": r.passed,
                        "message": r.message
                    }
                    for r in suite.results
                ]
            }
            report["suites"].append(suite_report)
        
        return report
    
    def print_summary(self):
        """Özetin yazdır."""
        from pathlib import Path as PathLib
        report = self.generate_report()
        
        print("\n" + "="*60)
        print("GENEL ÖZET")
        print("="*60)
        print(f"Toplam Test Suitleri: {len(self.suites)}")
        print(f"Toplam Testler: {report['total_tests']}")
        print(f"✓ Başarılı: {report['passed']}")
        print(f"✗ Başarısız: {report['failed']}")
        print(f"📊 Başarı Oranı: {report['success_rate']:.1f}%")
        print(f"⏱ Toplam Süre: {report['duration_seconds']:.2f}s")
        
        # Suite başarı oranları
        print(f"\n{'Suite':<30} {'Başarı':<20} {'Durum':<10}")
        print("-"*60)
        for suite in self.suites:
            rate = suite.get_success_rate()
            stats = suite.get_stats()
            status = "✓" if rate == 100 else "⚠" if rate >= 80 else "✗"
            print(f"{suite.name:<30} {rate:.1f}% ({stats['passed']}/{stats['total']:<2}) {status:<10}")
        
        # Başarısız testler
        if report['failed'] > 0:
            print(f"\n{'='*60}")
            print("BAŞARISIZ TESTLER")
            print("="*60)
            for suite in self.suites:
                failed_tests = [r for r in suite.results if not r.passed]
                if failed_tests:
                    print(f"\n{suite.name}:")
                    for test in failed_tests:
                        print(f"  ✗ {test.name}")
                        if test.message:
                            print(f"    └─ {test.message}")
        
        # Öneriler
        print(f"\n{'='*60}")
        print("ÖNERİLER")
        print("="*60)
        
        if report['failed'] > 0:
            print("""
✓ Hemen yapılması gerekenler:
  1. Bağımlılıkları yükle:
     conda env create -f environment.yml -y
     conda activate tefsir-dizini
  
  2. Testleri tekrar çalıştır:
     python3 run_tests_full.py
  
  3. Pytest ile tam test suitesini çalıştır:
     pytest tests/ -v --cov=src
""")
        else:
            print("""
✓ Tüm testler başarılı! Sonraki adımlar:
  1. GUI testleri ekle
  2. Export modülü testleri yaz
  3. E2E testler oluştur
  4. Performance testleri çalıştır
""")
        
        # JSON raporu kaydet
        report_path = PathLib(__file__).parent / "test_report.json"
        with open(report_path, "w", encoding="utf-8") as f:
            json.dump(report, f, indent=2, ensure_ascii=False)
        print(f"\n📝 Rapor kaydedildi: {report_path}")
        
        return report['failed'] == 0


def run_full_tests():
    """Tüm testleri çalıştır."""
    from pathlib import Path as PathLib
    
    reporter = TestReporter()
    
    # === PROJE YAPISI ===
    print("\n" + "╔" + "="*58 + "╗")
    print("║" + " "*10 + "Tefsir Dizini - Kapsamlı Test Paketi v2" + " "*8 + "║")
    print("║" + " "*58 + "║")
    print("║" + f" Başlama: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}" + " "*26 + "║")
    print("╚" + "="*58 + "╝")
    
    # Test 1: Project Structure
    suite1 = TestSuite("PROJE YAPISI TESTLERİ")
    base_path = PathLib(__file__).parent
    folders = [
        ("src", "src"),
        ("src/core", "src/core"),
        ("src/gui", "src/gui"),
        ("src/utils", "src/utils"),
        ("src/exporters", "src/exporters"),
        ("src/i18n", "src/i18n"),
        ("src/sources", "src/sources"),
        ("tests", "tests"),
        ("config", "config"),
        ("resources", "resources"),
    ]
    
    for folder_name, folder_path in folders:
        path = base_path / folder_path
        result = TestResult(f"Klasör: {folder_name}", path.exists())
        suite1.add_result(result)
        suite1.add_result(result)
    
    suite1.print_results()
    reporter.add_suite(suite1)
    
    # Test 2: Core Imports
    suite2 = TestSuite("MODÜL İMPORT TESTLERİ")
    modules = [
        ("Project", "src.core.project", "Project"),
        ("CacheManager", "src.core.cache", "CacheManager"),
        ("File Utils", "src.utils.file_utils", "load_json"),
        ("HTML Processor", "src.utils.html_processor", "wrap_arabic_text"),
        ("Text Utils", "src.utils.text_utils", "format_surah_ayah"),
    ]
    
    for name, module_name, attribute in modules:
        try:
            module = __import__(module_name, fromlist=[attribute])
            obj = getattr(module, attribute, None)
            result = TestResult(f"{name}", obj is not None)
        except Exception as e:
            result = TestResult(f"{name}", False, str(e)[:50])
        suite2.add_result(result)
    
    suite2.print_results()
    reporter.add_suite(suite2)
    
    # Test 3: Cache Manager
    suite3 = TestSuite("CACHE MANAGER TESTLERİ")
    try:
        import tempfile
        from src.core.cache import CacheManager
        
        with tempfile.TemporaryDirectory() as tmpdir:
            cm = CacheManager(cache_dir=PathLib(tmpdir))
            
            # Test 3.1
            cm.save_to_cache("source1", 1, "tafsir001", 1, "<p>Test</p>")
            retrieved = cm.get_cached_content("source1", 1, "tafsir001", 1)
            suite3.add_result(TestResult("Kaydet ve al", retrieved == "<p>Test</p>"))
            
            # Test 3.2
            suite3.add_result(TestResult("Cache var mı", cm.is_cached("source1", 1, "tafsir001", 1)))
            
            # Test 3.3
            suite3.add_result(TestResult("Nonexistent", cm.get_cached_content("x", 1, "y", 1) is None))
            
            # Test 3.4
            cm.save_not_found("source1", 2, "tafsir001", 1)
            suite3.add_result(TestResult("Not found marker", cm.is_not_found("source1", 2, "tafsir001", 1)))
            
    except Exception as e:
        suite3.add_result(TestResult("Cache Suite", False, str(e)[:50]))
    
    suite3.print_results()
    reporter.add_suite(suite3)
    
    # Test 4: File Utils
    suite4 = TestSuite("DOSYA İŞLEMLERİ TESTLERİ")
    try:
        import tempfile
        from src.utils.file_utils import load_json, save_json
        
        with tempfile.TemporaryDirectory() as tmpdir:
            test_data = {"name": "Test", "unicode": "الحمد لله"}
            json_path = PathLib(tmpdir) / "test.json"
            save_json(json_path, test_data)
            
            suite4.add_result(TestResult("JSON kaydet", json_path.exists()))
            
            loaded = load_json(json_path)
            suite4.add_result(TestResult("JSON yükle", loaded == test_data))
            
            suite4.add_result(TestResult("Unicode korundu", loaded.get("unicode") == "الحمد لله"))
            
            nested_path = PathLib(tmpdir) / "a" / "b" / "c" / "test.json"
            save_json(nested_path, {"test": "nested"})
            suite4.add_result(TestResult("İçiçe dizinler", nested_path.exists()))
            
    except Exception as e:
        suite4.add_result(TestResult("File Utils Suite", False, str(e)[:50]))
    
    suite4.print_results()
    reporter.add_suite(suite4)
    
    # Test 5: HTML Processing
    suite5 = TestSuite("HTML İŞLEME TESTLERİ")
    try:
        from src.utils.html_processor import wrap_arabic_text, sanitize_html_for_epub, split_large_html
        
        # Arabic wrapping
        result = wrap_arabic_text('<p>Text بسم</p>')
        suite5.add_result(TestResult("Arapça sarma", 'rtl' in result.lower() or 'ar' in result.lower()))
        
        # HTML sanitization
        clean = sanitize_html_for_epub('<font color="red">Text</font>')
        suite5.add_result(TestResult("Font etiketini kaldır", '<font' not in clean and 'Text' in clean))
        
        # Attribute removal
        clean = sanitize_html_for_epub('<p id="main">Test</p>')
        suite5.add_result(TestResult("ID niteliğini kaldır", 'id=' not in clean))
        
        # Empty handling
        suite5.add_result(TestResult("Boş string", sanitize_html_for_epub("") == ""))
        
        # Large HTML splitting
        small = "<p>Short</p>"
        parts = split_large_html(small)
        suite5.add_result(TestResult("Küçük HTML", len(parts) == 1))
        
        large = "<p>" + "X" * 10000 + "</p>"
        large_parts = split_large_html(large, max_chars=2000)
        suite5.add_result(TestResult("Büyük HTML split", len(large_parts) > 1))
        
    except Exception as e:
        suite5.add_result(TestResult("HTML Processing", False, str(e)[:50]))
    
    suite5.print_results()
    reporter.add_suite(suite5)
    
    # Test 6: Project Management
    suite6 = TestSuite("PROJE YÖNETİMİ TESTLERİ")
    try:
        import tempfile
        from src.core.project import Project
        
        with tempfile.TemporaryDirectory() as tmpdir:
            project = Project()
            tdp_path = project.create("Test", "Açıklama", PathLib(tmpdir))
            
            suite6.add_result(TestResult("Proje oluşturma", project.is_open))
            suite6.add_result(TestResult("TDP dosyası", tdp_path.exists()))
            suite6.add_result(TestResult("Proje adı", project.name == "Test"))
            suite6.add_result(TestResult("Proje dizini", project.project_dir.exists()))
            suite6.add_result(TestResult("Export dizini", (project.project_dir / "exports").exists()))
            
            project.save()
            suite6.add_result(TestResult("Proje kaydetme", True))
            
            project2 = Project()
            project2.open(tdp_path)
            suite6.add_result(TestResult("Proje açma", project2.is_open and project2.name == "Test"))
            
    except Exception as e:
        suite6.add_result(TestResult("Project Management", False, str(e)[:50]))
    
    suite6.print_results()
    reporter.add_suite(suite6)
    
    # Test 7: CLI (if available)
    suite7 = TestSuite("CLI PARSER TESTLERİ")
    try:
        from src.cli import create_parser
        parser = create_parser()
        suite7.add_result(TestResult("Parser oluşturma", parser is not None))
        
        args = parser.parse_args(["--cli"])
        suite7.add_result(TestResult("CLI bayrağı", args.cli is True))
        
    except ImportError as e:
        suite7.add_result(TestResult("CLI Parser", False, "ebooklib gerekli (conda env create -f environment.yml)"))
    except Exception as e:
        suite7.add_result(TestResult("CLI Parser", False, str(e)[:50]))
    
    suite7.print_results()
    reporter.add_suite(suite7)
    
    # Print summary and return
    success = reporter.print_summary()
    return 0 if success else 1


if __name__ == "__main__":
    exit_code = run_full_tests()
    sys.exit(exit_code)
