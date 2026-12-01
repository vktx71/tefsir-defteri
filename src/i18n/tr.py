"""Tefsir Defteri - Türkçe dil dosyası."""

# Uygulama genel
APP_NAME = "Tefsir Defteri"
from src import __version__ as APP_VERSION  # tek kaynak: src/__init__.py

# Genel mesajlar
WARNING = "Uyarı"
ERROR = "Hata"
UNEXPECTED_ERROR = (
    "Beklenmeyen bir hata oluştu: {}\n\n"
    "Uygulama açık kalmaya devam ediyor; değişikliklerinizi kaydedin. "
    "Hata ayrıntısı şu dosyaya yazıldı: {}"
)
INFO = "Bilgi"

# Menü - Dosya
MENU_FILE = "&Dosya"
MENU_NEW_PROJECT = "&Yeni Proje..."
MENU_OPEN_PROJECT = "Proje &Aç..."
MENU_RECENT_PROJECTS = "&Son Projeler"
MENU_SAVE = "&Kaydet"
MENU_PROJECT_SETTINGS = "Proje &Ayarları..."
MENU_CLOSE = "&Kapat"
MENU_EXIT = "&Çıkış"

# Menü - Düzenle
MENU_EDIT = "&Düzenle"
MENU_ADD_REMOVE_AYAH = "&Ayet Ekle/Çıkar..."
MENU_ADD_REMOVE_TAFSIR = "&Tefsir Ekle/Çıkar..."
MENU_EDIT_ORDER = "&Sıralamayı Düzenle..."

# Menü - Görünüm
MENU_VIEW = "&Görünüm"
MENU_PANEL_COUNT = "Panel &Sayısı"
MENU_PANEL_COUNT_1 = "&1 Panel"
MENU_PANEL_COUNT_2 = "&2 Panel"
MENU_PANEL_COUNT_3 = "&3 Panel"
MENU_PANEL_ORIENTATION = "Bölme &Yönü"
MENU_ORIENTATION_HORIZONTAL = "&Yatay"
MENU_ORIENTATION_VERTICAL = "&Dikey"
MENU_THEME = "&Tema"
MENU_THEME_LIGHT = "&Açık"
MENU_THEME_DARK = "&Koyu"
MENU_READER_FULLSCREEN = "Tam Ekran Okuma &Modu\tF11"
MENU_EXIT_READER_FULLSCREEN = "Tam Ekran Okuma Modundan &Çık\tF11"

# Toolbar
TOOLBAR_MAIN = "Ana Araç Çubuğu"
TOOLBAR_EXPORT_EPUB = "E-Kitap Oluştur"
TOOLBAR_EXPORT_PDF = "PDF Oluştur"
TOOLBAR_EXPORT_HTML = "HTML Dışa Aktar"
TOOLBAR_READER_FULLSCREEN = "Tam Ekran"
TOOLBAR_EXIT_READER_FULLSCREEN = "Normal Mod"
TOAST_FULLSCREEN_HINT = "Tam ekran modu   |   ESC ile çıkabilirsiniz"

# Menü - Araçlar
MENU_TOOLS = "A&raçlar"
MENU_CACHE_MANAGEMENT = "Önbellek &Yönetimi..."
MENU_DETECT_CROSSREFS = "&Yönlendirme Taraması..."
MENU_REDOWNLOAD_ALL = "Projedeki Tüm Ayet Tefsirlerini Yeniden &İndir..."
MENU_EXPORT_EPUB = "&E-Kitap Oluştur (EPUB)..."
MENU_EXPORT_PDF = "&PDF Oluştur..."
MENU_EXPORT_HTML = "&HTML Olarak Dışa Aktar..."
MENU_APP_SETTINGS = "&Uygulama Ayarları..."

# Menü - Yardım
MENU_HELP = "&Yardım"
MENU_ABOUT = "&Hakkında"
MENU_CHECK_UPDATES = "&Güncellemeleri Denetle..."

# Guncelleme
UPDATE_TITLE = "Güncelleme"
UPDATE_UP_TO_DATE = "Kurulu sürüm güncel."
UPDATE_AVAILABLE = (
    "Yeni sürüm bulundu: {}.\n\nŞimdi indirilip kurulsun mu? Kurulum "
    "sırasında uygulama kapanır, kurulum bitince yeniden açılır."
)
UPDATE_AVAILABLE_MANUAL = (
    "Yeni sürüm bulundu: {}.\n\nBu kurulum kendini güncelleyemez "
    "(Flatpak ya da kaynaktan kurulum). Yayın sayfası açılsın mı?"
)
UPDATE_DOWNLOADING = "Sürüm {} indiriliyor..."
UPDATE_PROGRESS = "{} / {} MB"
UPDATE_ERROR = "Güncelleme yapılamadı: {}"
UPDATE_CHECK_FAILED = "Güncelleme denetlenemedi: {}"
SETTINGS_CHECK_UPDATES = "Açılışta yeni sürüm olup olmadığını denetle"

# Proje Sihirbazı
WIZARD_TITLE = "Yeni Proje Oluştur"
WIZARD_STEP_SETTINGS = "Proje Ayarları"
WIZARD_STEP_AYAHS = "Ayet Seçimi"
WIZARD_STEP_TAFSIRS = "Tefsir Seçimi"
WIZARD_STEP_DOWNLOAD = "İndirme"

WIZARD_PROJECT_NAME = "Proje Adı:"
WIZARD_PROJECT_DESC = "Proje Açıklaması:"
WIZARD_PROJECT_PATH = "Proje Yolu:"
WIZARD_GROUPING_MODE = "Gruplama Modu:"
WIZARD_GROUPING_TAFSIR = "Tefsir Bazlı"
WIZARD_GROUPING_TAFSIR_DESC = "Her tefsir altında sureler ve ayetler listelenir."
WIZARD_GROUPING_AYAH = "Ayet Bazlı"
WIZARD_GROUPING_AYAH_DESC = "Her ayet altında o ayetin farklı tefsirleri listelenir."
WIZARD_COVER_SETTING = "Kapak Ayarı:"
WIZARD_COVER_AUTO = "Otomatik Oluştur"
WIZARD_COVER_CUSTOM = "Elle Yükle"
WIZARD_COVER_NONE = "Kapak Yok"
WIZARD_COVER_FILE = "Kapak dosyası:"
WIZARD_COVER_BROWSE = "Kapak Seç..."
WIZARD_COVER_FILTER = "Resimler (*.png *.jpg *.jpeg)"
WIZARD_COVER_FILE_MISSING = "Kapak dosyası seçmediniz."
EXPORT_OVERWRITE_TITLE = "Dosya var"
EXPORT_OVERWRITE_QUESTION = "Dosya var, üzerine yazılsın mı?\n{}"

WIZARD_SELECT_ALL = "Tümünü Seç"
WIZARD_DESELECT_ALL = "Tümünü Kaldır"

TAFSIR_PINNED_SECTION = "── Sabit Tefsirler ──────────────────"
TAFSIR_PIN_TOOLTIP = "Sabitle (varsayılan seçili)"
TAFSIR_UNPIN_TOOLTIP = "Sabitlemeyi Kaldır"
WIZARD_SELECT_SURAH = "Sure:"
WIZARD_ALL_SURAHS = "Tümü"
WIZARD_ALL_AYAHS = "Tümü"

WIZARD_NEXT = "Sonraki"
WIZARD_PREVIOUS = "Önceki"
WIZARD_FINISH = "Bitir"
WIZARD_CANCEL = "İptal"
WIZARD_START_PROJECT = "Projeyi Başlat"

# Hızlı Döküman Sihirbazı
QUICK_DOC_TITLE = "Hızlı Döküman Oluştur"
QUICK_DOC_STEP_EXPORT = "Döküman Ayarları"
QUICK_DOC_INFO = "Döküman Bilgileri"
QUICK_DOC_NAME = "Ad:"
QUICK_DOC_DESC = "Açıklama:"
QUICK_DOC_FORMAT = "Çıktı Formatı (birden fazla seçilebilir)"
QUICK_DOC_SAVE_PATH = "Kayıt Yeri:"
QUICK_DOC_EXPORTING = "Döküman oluşturuluyor... ({})"
QUICK_DOC_ERROR = "Döküman oluşturulurken hata oluştu: {}"
QUICK_DOC_NO_FORMAT = "Lütfen en az bir çıktı formatı seçin."

# İndirme
DOWNLOAD_CACHED = "Önbellekte: {}"
DOWNLOAD_DOWNLOADED = "İndirilen: {}"
DOWNLOAD_REMAINING = "Kalan: {}"
DOWNLOAD_PROGRESS = "İndiriliyor: {} - Sure {}, Ayet {}"
DOWNLOAD_COMPLETE = "İndirme tamamlandı."
DOWNLOAD_ERROR = "İndirme hatası: {}"
DOWNLOAD_SCAN_PHASE = "Önbellek taranıyor..."
DOWNLOAD_DL_PHASE = "İndiriliyor..."
DOWNLOAD_SCANNED = "Taranan: {}/{}"
DOWNLOAD_CANCELLING = "İptal ediliyor, devam eden indirme bitiriliyor..."
DOWNLOAD_FAILED = "İndirilemeyen: {}"
DOWNLOAD_NOT_FOUND = "Bulunamayan: {}"

# Indirme penceresi sekmeleri
DOWNLOAD_TAB_DONE = "İndirilenler ({})"
DOWNLOAD_TAB_MISSING = "Bulunamayanlar ({})"
DOWNLOAD_TAB_ERRORS = "Hatalar ({})"
DOWNLOAD_TAB_DONE_EMPTY = "Henüz indirilen yok."
DOWNLOAD_TAB_MISSING_EMPTY = "Bulunamayan tefsir yok."
DOWNLOAD_TAB_ERRORS_EMPTY = "Hata yok."
DOWNLOAD_MISSING_HINT = (
    "Bu ayetlerin tefsiri kaynakta yok. Yeniden denemek sonucu değiştirmez; "
    "belgede bu ayetler boş görünür."
)
DOWNLOAD_ERRORS_HINT = (
    "Bu ayetler indirilemedi. Kaynakta içerik olabilir; "
    "yeniden indirmeyi deneyebilirsiniz."
)
DOWNLOAD_ITEM_LINE = "{} - Sure {}, Ayet {}"
DOWNLOAD_ITEM_LINE_REASON = "{} - Sure {}, Ayet {} - {}"
DOWNLOAD_SUMMARY = (
    "Önbellekte: {} / İndirilen: {} / Bulunamayan: {} / Hata: {}"
)
DOWNLOAD_BTN_CLOSE = "Kapat"

# Indirme basarisizlik sebepleri
DL_REASON_NOT_FOUND = "Kaynakta bu ayetin tefsiri yok"
DL_REASON_HTTP = "Sunucu {} yanıtı verdi"
DL_REASON_NETWORK = "Ağ hatası ({})"
DL_REASON_BLOCKED = "Adres güvenlik denetiminden geçmedi"
DL_REASON_NO_SOURCE = "Kaynak tanımı eksik ya da adres kalıbı yok"
DL_REASON_MISALIGNED = "Kaynakta hizasız: dönen tefsir metni bu ayete ait değil"
DL_REASON_NO_CONTENT = "Sayfa indirildi ama tefsir içeriği ayıklanamadı"
DL_REASON_NO_SURAH_URL = "Bu sure için kaynak adresi üretilemedi (sure listesi yüklenmemiş olabilir)"
DL_REASON_CACHE_WRITE = "İçerik önbelleğe yazılamadı"
DL_REASON_CANCELLED = "İptal edildi"
DL_REASON_EXCEPTION = "Beklenmeyen hata: {}"
DL_REASON_UNKNOWN = "İndirilemedi"
DL_REASON_SURAH_MAP = "Sure listesi indirilemedi: {}"
DL_REASON_SURAH_MAP_EMPTY = "Sure listesi boş geldi (sayfada ayet bağlantısı bulunamadı)"

# Karşılama Ekranı
WELCOME_TITLE = "Tefsir Defteri"
WELCOME_SUBTITLE = "Kur'an tefsirlerinizi düzenleyin ve e-kitap olarak dışa aktarın"
WELCOME_RECENT_PROJECTS = "Son Projeler"
WELCOME_NO_RECENT = "Henüz açılmış proje yok."
WELCOME_NEW_PROJECT = "Yeni Proje Oluştur"
WELCOME_OPEN_PROJECT = "Proje Aç"
WELCOME_QUICK_DOC = "Hızlı Döküman Oluştur"
WELCOME_LAST_OPENED = "Son açılma: {}"
A11Y_PROJECT_CARD = "Projeyi aç: {}"
A11Y_PROJECT_CARD_DESC = "Enter ya da Boşluk projeyi açar, Menü tuşu proje menüsünü açar"
A11Y_PROJECT_MENU = "Proje menüsü"

# Okuma Paneli
READER_WELCOME = "Hoşgeldiniz"
READER_WELCOME_MSG = "Sol taraftaki panelden bir seçeneğe çift tıklayın, Enter tuşuna basın veya sürükleyip bu alana bırakın."
READER_NO_CONTENT = "Bu tefsirde ilgili ayet bulunmamaktadır."

# Treeview
TREE_GROUPING_TAFSIR = "Tefsir bazlı gruplama"
TREE_GROUPING_AYAH = "Ayet bazlı gruplama"
TREE_ADD_TAFSIR = "Tefsir ekle/çıkar"
TREE_ADD_AYAH = "Ayet ekle/çıkar"

# Sağ tık menüleri
CONTEXT_REMOVE_TAFSIR = "{} tefsirini projeden çıkar"
CONTEXT_IGNORE_SURAH = "Bu sureyi {} tefsirinde listeleme"
CONTEXT_REMOVE_SURAH = "Bu sureyi projeden çıkar"
CONTEXT_IGNORE_AYAH = "Bu ayeti {} tefsirinde listeleme"
CONTEXT_OPEN_NEW_TAB = "Yeni sekmede aç"
CONTEXT_REMOVE_AYAH = "Bu ayeti projeden çıkar"

# Proje Ayarları Diyaloğu
PROJECT_SETTINGS_TITLE = "Proje Ayarları"
PROJECT_SETTINGS_GENERAL = "Genel"
PROJECT_SETTINGS_PDF = "PDF"
PROJECT_SETTINGS_EPUB = "EPUB"
PROJECT_SETTINGS_HTML = "HTML"

# Dışa aktarma ayarları
EXPORT_INCLUDE_COVER = "Kapak ekle"
EXPORT_INCLUDE_TOC = "İçindekiler ekle"
EXPORT_EMBED_FONT = "HTML'ye Arapça yazı tipini göm"
EXPORT_EMBED_FONT_TIP = (
    "Amiri yazı tipi HTML dosyasının içine konur; Arapça metin her "
    "bilgisayarda aynı görünür ama dosya yaklaşık 1,2 MB büyür. Kapalıyken "
    "okuyucunun bilgisayarındaki Arapça yazı tipi kullanılır."
)
EXPORT_FONT_SIZE = "Yazı boyutu:"
EXPORT_MERGE_REPEATS = "Ardışık ayetlerde aynı tefsir metnini tek bölümde birleştir"
EXPORT_MERGE_REPEATS_TIP = (
    "Klasik tefsirler ayetleri gruplayarak yorumlar; kaynak aynı metni "
    "gruptaki her ayet için verir. Açıkken bu metin bir kez basılır ve "
    "başlık ayet aralığını gösterir (örnek: Ayet 38-40)."
)

# Uygulama Ayarları
SETTINGS_TITLE = "Uygulama Ayarları"
SETTINGS_THEME = "Uygulama Teması:"
SETTINGS_THEME_LIGHT = "Açık"
SETTINGS_THEME_DARK = "Koyu"
SETTINGS_CACHE_DIR = "Önbellek Dizini:"
SETTINGS_PROJECT_DIR = "Varsayılan Proje Dizini:"
SETTINGS_DELETE_CACHE = "İndirilmiş tefsirleri sil"
SETTINGS_DOWNLOAD_ALL = "Tüm tefsirleri indir"
TAFSIR_LANG_FILTER = "Dil:"
SETTINGS_LOCAL_GROUP = "Yerel Kaynaklar"
SETTINGS_LOCAL_HINT = (
    "Kendi diskinizdeki tefsir deposu. Kökünde tefsir-kunye.json bulunan "
    "klasörü seçin; metin diskinizde kalır, uygulama yalnız okur."
)
SETTINGS_LOCAL_ADD = "Yerel kaynak ekle..."
SETTINGS_LOCAL_REMOVE = "Kayıttan çıkar"
LOCAL_SOURCE_TITLE = "Yerel Kaynak"
LOCAL_SOURCE_ADDED = "Yerel kaynak eklendi: {} ({} tefsir)"
LOCAL_SOURCE_REMOVE_CONFIRM = (
    "{} kayıttan çıkarılsın mı? Depodaki dosyalara dokunulmaz."
)
LOCAL_SOURCE_UNREACHABLE = (
    "Bazı yerel kaynaklara erişilemiyor; devre dışı bırakıldılar. "
    "Depo taşındıysa Ayarlar'dan yeniden ekleyin."
)
TAFSIR_LANG_ALL = "Tüm diller"

# Panel Ayarları
SETTINGS_PANEL_GROUP = "Panel Ayarları"
SETTINGS_PANEL_COUNT = "Panel Sayısı:"
SETTINGS_PANEL_ORIENTATION = "Bölme Yönü:"

# Tefsir/Ayet yönetimi
MANAGER_TAFSIR_TITLE = "Tefsir Ekle/Çıkar"
MANAGER_AYAH_TITLE = "Ayet Ekle/Çıkar"
MANAGER_IGNORED_AYAHS = "Listelenmeyenler"
MANAGER_RESTORE = "Geri Al"

# Dışa Aktarma
EXPORT_TITLE = "Dışa Aktar"
EXPORT_FORMAT = "Format:"
EXPORT_EXPORTING = "Dışa aktarılıyor..."
EXPORT_COMPLETE = "Dışa aktarma tamamlandı."
EXPORT_ERROR = "Dışa aktarma hatası: {}"
EXPORT_STEP_PREPARING = "İçerik hazırlanıyor..."
EXPORT_STEP_PROCESSING = "Belge oluşturuluyor..."
EXPORT_STEP_WRITING = "Dosya yazılıyor..."

# Genel
BTN_OK = "Tamam"
BTN_YES = "Evet"
BTN_NO = "Hayır"
BTN_CANCEL = "İptal"
BTN_CLOSE = "Kapat"
BTN_APPLY = "Uygula"
BTN_BROWSE = "Göz at..."
BTN_UP = "Yukarı"
BTN_DOWN = "Aşağı"

# Hakkında
ABOUT_TITLE = "Hakkında"
ABOUT_TEXT = "Tefsir Defteri v{}\n\nKur'ân-ı Kerîm tefsirlerini indirip, düzenleyip, e-kitap olarak dışa aktaran masaüstü uygulaması."

# Kapak önizleme
COVER_PREVIEW = "Kapak Önizleme:"
COVER_PREVIEW_NONE = "Kapak yok"

# Ayet seçimi
SELECTED_AYAHS = "Seçilen Ayetler:"
REMOVE_SELECTION = "Seçimi Kaldır"

# Önbellek grubu
SETTINGS_CACHE_GROUP = "Önbellek"

# Sağ tık menüsü - ayet listeleme alt menü
CONTEXT_IGNORE_AYAH_SUBMENU = "Bu ayeti listeleme"

# Sağ tık menüsü - diğer tefsirlerde listeleme
CONTEXT_IGNORE_AYAH_EXCEPT = "Bu ayeti {} dışındaki tefsirlerde listeleme"

# Treeview - tefsir bulunamadı işareti
TREE_NOT_FOUND_MARK = " [mevcut değil]"

# Sağ tık menüsü - kaynak sayfa ve yeniden indirme
CONTEXT_VIEW_SOURCE_PAGE = "Kaynaktaki sayfayı gör"
CONTEXT_REDOWNLOAD = "Yeniden indir"

# İndirme diyaloğu başlık
DOWNLOAD_TITLE = "İndirme"

# Dışa aktarma hata mesajları
EXPORT_ERR_FORMAT_NOT_FOUND = "Format bulunamadı"
EXPORT_ERR_UNKNOWN = "Bilinmeyen hata"

# Önbellek kontrol
CACHE_CHECK_TITLE = "Önbellek Kontrolü"
CACHE_CHECK_MESSAGE = "Önbellek kontrol ediliyor..."

# Önbellek silme onay
CACHE_DELETE_CONFIRM = "Tüm önbellek dosyaları silinecek. Emin misiniz?"
CACHE_DELETE_CONFIRM_PATH = (
    "Şu dizindeki indirilmiş tefsir dosyaları silinecek:\n{}\n\n"
    "Bu dizindeki başka dosyalara dokunulmaz. Emin misiniz?"
)
SETTINGS_SAVE_ERROR = "Ayarlar kaydedilemedi: {}"

# Yeniden indirme onay
REDOWNLOAD_ALL_CONFIRM = "Projedeki tüm tefsirlerin önbelleği silinip yeniden indirilecek.\n\nDevam etmek istiyor musunuz?"
REDOWNLOAD_ALL_TITLE = "Tüm Tefsirleri Yeniden İndir"

# Önbellek taşıma
CACHE_MOVE_ERROR = "Önbellek dosyaları taşınırken hata oluştu: {}"
CACHE_MOVE_DIALOG_TITLE = "Önbellek Dizini Değişti"
CACHE_MOVE_DIALOG_MESSAGE = "Önbellek dizini değişti. Var olan önbellek dosyalarını ne yapmak istersiniz?"
CACHE_MOVE_OPTION_MOVE = "Yeni dizine taşı"
CACHE_MOVE_OPTION_DELETE = "Taşıma, eski önbelleği sil"
CACHE_MOVE_OPTION_KEEP = "Taşıma, eski önbellek kalsın"
CACHE_MOVE_PROGRESS_TITLE = "Önbellek Taşınıyor"
CACHE_MOVE_PROGRESS_MESSAGE = "Önbellek dosyaları yeni dizine taşınıyor. Lütfen bekleyin..."
CACHE_MOVE_SUCCESS = "Önbellek dosyaları başarıyla taşındı."
CACHE_MOVE_TARGET_EXISTS = (
    "Hedef dizinde 'sources' klasörü zaten var. Mevcut verinin "
    "silinmemesi için taşıma iptal edildi. Boş bir dizin seçin "
    "veya klasörü elle birleştirin."
)
CACHE_DELETE_SUCCESS = "Eski önbellek dosyaları silindi."

# Topluca tefsir indirme
BULK_DOWNLOAD_TITLE = "Tefsir İndirme"
BULK_DOWNLOAD_SELECT = "İndirmek istediğiniz tefsirleri seçin:"
BULK_DOWNLOAD_SELECT_ALL = "Tümünü Seç"
BULK_DOWNLOAD_DESELECT_ALL = "Seçimi Kaldır"
BULK_DOWNLOAD_NO_SELECTION = "Lütfen en az bir tefsir seçin."

# Hata mesajları
ERR_PROJECT_NOT_FOUND = "Proje dosyası bulunamadı: {}"
ERR_PROJECT_LOAD = "Proje yüklenirken hata oluştu: {}"
ERR_PROJECT_INVALID = "Proje dosyası geçerli bir TDP belgesi değil."
ERR_PROJECT_INVALID_NAME = "Proje adı geçerli bir dizin adı üretmiyor."
ERR_PROJECT_DIR_EXISTS = (
    "Bu adla dolu bir dizin zaten var: {}\n"
    "Proje yalnızca yeni ya da boş bir dizinde oluşturulabilir. "
    "Farklı bir ad seçin."
)
ERR_COVER_NOT_FOUND = "Kapak dosyası bulunamadı: {}"
ERR_COVER_FORMAT = "Kapak yalnızca PNG veya JPEG olabilir."
ERR_COVER_TOO_LARGE = "Kapak dosyası çok büyük. En fazla {} MB olmalı."
ERR_PDF_NO_FONTS = (
    "PDF oluşturulamıyor: sistemde hiç yazı tipi bulunamadı. "
    "Yazı tipi paketlerini kurun (örneğin noto-fonts ve "
    "ttf-scheherazade-new), ardından yeniden deneyin."
)
ERR_PDF_ENGINE_MISSING = (
    "PDF oluşturulamıyor: WeasyPrint çizim kütüphanelerini yükleyemedi.\n"
    "Windows'ta Pango kütüphanesi ayrıca kurulmalıdır; MSYS2 kurup "
    "'pacman -S mingw-w64-x86_64-pango' komutunu çalıştırın. Linux'ta "
    "pango, cairo ve gdk-pixbuf2 paketlerinin kurulu olduğundan emin "
    "olun.\n"
    "EPUB ve HTML dışa aktarımı bu kütüphaneler olmadan da çalışır.\n"
    "Ayrıntı: {}"
)
ERR_PROJECT_TOO_LARGE = (
    "Proje dosyası çok büyük ({} KB). İzin verilen en fazla boyut: {} KB."
)
ERR_PROJECT_SAVE = "Proje kaydedilirken hata oluştu: {}"
ERR_PROJECT_NEWER_SCHEMA = (
    "Bu proje uygulamanın daha yeni bir sürümüyle kaydedilmiş. Bilinmeyen "
    "alanlar kaybolmasın diye bu sürümde salt okunur açıldı; değişiklikler "
    "kaydedilmez. Uygulamayı güncelleyin."
)
ERR_PROJECT_CONFLICT = (
    "Proje dosyası açıldıktan sonra başka bir pencere ya da program "
    "tarafından değiştirildi; üzerine yazılmadı:\n{}\n\n"
    "Diskteki sürümü korumak için projeyi kapatıp yeniden açın."
)
ERR_DOWNLOAD = "İndirme sırasında hata oluştu: {}"
ERR_EXPORT = "Dışa aktarma sırasında hata oluştu: {}"
ERR_CACHE = "Önbellek hatası: {}"
ERR_NO_PROJECT = "Açık bir proje yok."
ERR_ENCODING = "Karakter kodlama hatası: {}"

# Durum çubuğu
STATUS_READY = "Hazır"
STATUS_LOADING = "Yükleniyor..."
STATUS_SAVING = "Kaydediliyor..."
STATUS_DOWNLOADING = "İndiriliyor..."
STATUS_EXPORTING = "Dışa aktarılıyor..."

# Çapraz referans tespiti
CROSSREF_TITLE = "Yönlendirme Taraması"
CROSSREF_KEYWORD_LABEL = "Arama kelimesi ({}):"
CROSSREF_KEYWORD_PLACEHOLDER = "Boş bırakılırsa bu kaynak taranmaz"
CROSSREF_KEYWORD_TOOLTIP = "Birden fazla kelimeyi virgülle ayırın. Değişiklik bu projeye kaydedilir; boş bırakılırsa bu kaynak taranmaz."
SETTINGS_CROSSREF_GROUP = "Yönlendirme arama kelimeleri"
SETTINGS_CROSSREF_HINT = "Kaynak başına varsayılan arama kelimesi. Birden fazla kelimeyi virgülle ayırın. Projede ayrıca kelime kaydedilmişse o geçerlidir."
CROSSREF_SCAN = "Tara"
CROSSREF_SCANNING = "Taranıyor... ({}/{})"
CROSSREF_FOUND = "{} yönlendirme bulundu ({} tanesi projede yok)"
CROSSREF_FOUND_WITH_IGNORED = (
    "{} yönlendirme bulundu: {} tanesi listede, {} tanesi yok sayıldı "
    "({} tanesi projede yok)"
)
CROSSREF_NO_RESULT = "Yönlendirme bulunamadı."
CROSSREF_ADD_SELECTED = "Seçilenleri Projeye Ekle"
CROSSREF_COL_LOCATION = "Konum"
CROSSREF_COL_REF = "Yönlendirme"
CROSSREF_COL_STATUS = "Durum"
CROSSREF_STATUS_EXISTS = "Projede mevcut"
CROSSREF_STATUS_MISSING = "Projede yok"
CROSSREF_ADDED = "{} ayet projeye eklendi."
CROSSREF_SNIPPET_LABEL = "Eşleşen metin:"
CROSSREF_IGNORE_EXCEPT_ASK = "Eklenen ayetler sadece yönlendiren tefsirde görünsün mü?"
CROSSREF_EXTENDED_SCAN = "Genişletilmiş yönlendirme taraması"
CROSSREF_EXTENDED_SCAN_TOOLTIP = "İşaretlenirse tüm ayetlerde arama yapar. İşaretsiz ise sadece kısa içerikli ayetleri tarar (başka ayete yönlendirme yapan ayetler)."
CROSSREF_CHECK_BUTTON = "Yönlendirmeleri Kontrol Et"
CROSSREF_CHECKING = "Kontrol ediliyor... {}/{}"
CROSSREF_ADD_AYAH = "Ayeti Ekle"
CROSSREF_REMOVE_AYAH = "Ayeti Kaldır"
CROSSREF_SECTION_TITLE = "Yönlendirme Kontrolü"
CROSSREF_SUSPECT_MARK = "şüpheli"
CROSSREF_SUSPECT_REASONS = {
    "dipnot": "Köşeli çift parantez içindeki dipnotta geçiyor",
    "kitap_adi": "Sayıdan önce tırnak içinde kitap adı var",
    "cilt_sayfa": "Sayıdan sonra cilt bölü sayfa ayracı var",
}
CROSSREF_CONTEXT_LABEL = "Bağlam:"

# Karşılama ekranı proje kartı menüsü
PROJECT_MENU_DELETE = "Projeyi Sil"
PROJECT_MENU_REMOVE_FROM_RECENT = "Son Projelerden Kaldır"
PROJECT_MENU_EXPORT_EPUB = "EPUB Çıktı Al"
PROJECT_MENU_EXPORT_PDF = "PDF Çıktı Al"
PROJECT_MENU_EXPORT_HTML = "HTML Çıktı Al"
PROJECT_DELETE_CONFIRM = "'{name}' projesini silmek istediğinizden emin misiniz?\n\nSilinecek: {path}\n\nBu işlem geri alınamaz!"
PROJECT_DELETED = "Proje silindi."
PROJECT_REMOVED_FROM_RECENT = "Proje son projelerden kaldırıldı."

# Ayet seçim ekranı
AYAH_RANGE_PLACEHOLDER = "Ayet no gir"
AYAH_CLEAR_ALL = "Tümünü Kaldır"
AYAH_RANGE_ERROR = "Geçersiz aralık formatı!"
AYAH_RANGE_HELP_TITLE = "Ayet Numarası Girişi Yardımı"
AYAH_RANGE_HELP_TEXT = """Metin kutusuna ayet numaraları girerek hızlıca seçim yapabilirsiniz.

KULLANIM ÖRNEKLERİ:

• Tek ayet seçimi:
  5  →  5. ayeti seç

• Virgülle ayrılmış ayetler:
  1,3,5,7  →  1, 3, 5 ve 7. ayetleri seç

• Aralık seçimi (tire ile):
  4-8  →  4'ten 8'e kadar tüm ayetleri seç (4, 5, 6, 7, 8)

• Karışık kullanım:
  1,3,5-10,15  →  1, 3, 5-10 arası ve 15. ayetleri seç

• Ayetleri kaldırma (başına --):
  --4-8  →  4-8 arası ayetlerin seçimini kaldır
  --3,5,7  →  3, 5 ve 7. ayetlerin seçimini kaldır

NOT: Bu işlemler sadece o an seçili olan sure için geçerlidir."""

# Font uyarıları
FONT_WARNING_TITLE = "Eksik Font Uyarısı"
FONT_WARNING_MSG = "Aşağıdaki fontlar sistemde bulunamadı:\n{}\nArapça metinler düzgün görüntülenemeyebilir."

# Arka plan indirme
BG_DOWNLOAD_SCANNING = "Taranıyor... 🔍"
BG_DOWNLOAD_DOWNLOADING = "İndiriliyor..."
BG_DOWNLOAD_COMPLETED = "İndirme tamamlandı ✅"
BG_DOWNLOAD_ERROR = "İndirme hatası ⚠️"
BG_DOWNLOAD_COMPLETED_MISSING = "İndirme bitti; bazı ayetlerin tefsiri kaynakta yok"
BG_DOWNLOAD_CANCELLED = "İndirme iptal edildi"
BG_DOWNLOAD_PROGRESS = "İndiriliyor: {}/{}"
BG_DOWNLOAD_QUEUED_EXPORT = "İndirme bitince export yapılacak 📦"
BG_DOWNLOAD_TOOLTIP = "İndirme durumunu görmek için tıklayın"
BG_DOWNLOAD_FIRST_TIME_TOOLTIP = "💡 Ayetler arka planda indiriliyor. Detaylar için buraya tıklayın."

# Export kuyruğa alma
EXPORT_QUEUE_TITLE = "İndirme Devam Ediyor"
EXPORT_QUEUE_MESSAGE = "Arka planda {} ayet tefsiri indiriliyor.\n\nİndirme bitince otomatik olarak döküman oluşturulsun mu?"
EXPORT_QUEUE_YES = "İndirme Bitince Oluştur"
EXPORT_QUEUE_NO = "İptal"
EXPORT_QUEUED = "Export kuyruğa alındı. İndirme bitince otomatik başlayacak."
EXPORT_QUEUE_BLOCKED_TITLE = "İndirme Eksik Bitti"
EXPORT_QUEUE_BLOCKED_CANCELLED = "İndirme iptal edildiği için içerik eksik olabilir.\n\nDöküman yine de oluşturulsun mu?"
EXPORT_QUEUE_BLOCKED_ERRORS = "{} içerik indirilemedi. Döküman eksik olacak.\n\nYine de oluşturulsun mu?"

# Otomatik indirme iş yükü
BG_DOWNLOAD_LARGE_TITLE = "Büyük İndirme"
BG_DOWNLOAD_LARGE_MESSAGE = "Bu proje {ayahs} ayet ve {tafsirs} tefsir içeriyor; toplam {items} indirme işi anlamına geliyor.\n\nArka plan indirmesi başlatılsın mı?"

# Arka plan indirme kapanışta
BG_DOWNLOAD_CLOSE_WAIT = "Arka plan indirmesi durduruluyor..."
BG_DOWNLOAD_START_BLOCKED = "Önceki arka plan indirmesi durdurulamadı, yeni indirme başlatılmadı.\n\nBir süre sonra yeniden deneyin."

# Önbellek yeniden bağlama ve kapanış hataları
CACHE_BUSY_ERROR = "Arka plan indirmesi durdurulamadı. Önbellek dizini şu anda değiştirilemiyor.\n\nİndirme bittikten sonra yeniden deneyin."
PROJECT_CONFLICT_OVERWRITE = (
    "Proje dosyası açıldıktan sonra başka bir pencere ya da program "
    "tarafından değiştirildi:\n{}\n\n"
    "Bu penceredeki sürüm diskteki sürümün üzerine yazılsın mı? "
    "Hayır derseniz dosyaya dokunulmaz."
)
CLOSE_SAVE_FAILED = "Proje kaydedilemedi: {}\n\nÇıkılırsa kaydedilmemiş değişiklikler kaybolacak. Yine de çıkılsın mı?"
NEW_PROJECT_NOT_OPENED = "Açık proje kaydedilemediği için yeni projeye geçilmedi.\n\nYeni proje şu dosyada oluşturuldu:\n{}"

# Capraz referans yok sayma ve durum cubugu simgesi (0.16.0)
CROSSREF_IGNORE = "Yok Say"
CROSSREF_UNIGNORE = "Yok Saymayı Geri Al"
CROSSREF_SHOW_IGNORED = "Yok sayılanları göster"
CROSSREF_STATUS_IGNORED = "Yok sayıldı"
CROSSREF_STATUS_NAME = "Çözülmemiş yönlendirme"
CROSSREF_STATUS_TOOLTIP = "Çözülmemiş yönlendirme: {}"
CROSSREF_STATUS_TOOLTIP_SCANNING = "Çözülmemiş yönlendirme: {} (taranıyor)"
CROSSREF_STATUS_TOOLTIP_WAITING = "Çözülmemiş yönlendirme: {} (indirme bitince taranacak)"
CROSSREF_STATUS_DESC = "Yönlendirme taraması penceresini açmak için Enter ya da Boşluk tuşuna basın"

# Okuma paneli klavye gecisi (0.17.0)
READER_PANEL_ANNOUNCE = "Panel {}: {}"
READER_PANEL_ANNOUNCE_EMPTY = "Panel {}"
READER_PANEL_ACTIVE = "etkin"
MENU_NEXT_PANEL = "&Sonraki Panel"
MENU_PREV_PANEL = "Ö&nceki Panel"

# PDF temasi (0.17.0)
PDF_THEME_LABEL = "PDF teması:"
PDF_THEME_LIGHT = "Açık"
PDF_THEME_DARK = "Koyu"
PDF_THEME_BOTH = "İkisi birden (iki ayrı dosya)"
SETTINGS_PDF_THEME = "Varsayılan PDF teması:"
