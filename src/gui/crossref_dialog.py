"""Capraz referans tespit dialogu."""

import threading

from PyQt6.QtCore import Qt, QThread, QTimer, pyqtSignal
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel, QLineEdit,
    QPushButton, QProgressBar, QTreeWidget, QTreeWidgetItem,
    QGroupBox, QFormLayout, QTextEdit, QCheckBox, QHeaderView,
    QScrollArea, QSizePolicy, QStyle, QWidget
)

from src.i18n import tr
from src.gui.a11y import buddy_label, accessible_text
from src.gui import msgbox
from src.utils.text_utils import crossref_status_text


class CrossRefWorker(QThread):
    """Arka planda capraz referans tarayan is parcacigi."""

    finished = pyqtSignal(list)

    def __init__(self, detector, ayahs, tafsirs, keyword_overrides,
                 ignored_checker=None, extended_scan=True):
        super().__init__()
        self._detector = detector
        self._ayahs = ayahs
        self._tafsirs = tafsirs
        self._keyword_overrides = keyword_overrides
        self._ignored_checker = ignored_checker
        self._extended_scan = extended_scan

        self.lock = threading.Lock()
        self.scanned = 0
        self.total = 0

    def run(self):
        def progress_cb(scanned, total):
            with self.lock:
                self.scanned = scanned
                self.total = total

        results = self._detector.scan(
            self._ayahs, self._tafsirs,
            keyword_overrides=self._keyword_overrides,
            ignored_checker=self._ignored_checker,
            progress_callback=progress_cb,
            extended_scan=self._extended_scan,
        )
        self.finished.emit(results)


class CrossRefDialog(QDialog):
    """Capraz referans tespit ve ekleme dialogu."""

    # Sonuclar ya da yok sayma/ekleme degisti; ana pencere sayaci yeniler
    results_changed = pyqtSignal(list)

    # Acilista istenen boyut (ekrana sigacak sekilde kisilir)
    INITIAL_SIZE = (900, 720)
    # Liste en az bu kadar satir gostersin
    MIN_VISIBLE_RESULT_ROWS = 5
    # Kelime grubunda kaydirmadan gorunen en cok satir
    KEYWORD_VISIBLE_ROWS = 3

    def __init__(self, project, detector, surahs_config, parent=None,
                 initial_results=None):
        super().__init__(parent)
        self.setWindowTitle(tr.CROSSREF_TITLE)
        self.setMinimumSize(650, 500)

        self._project = project
        self._detector = detector
        self._surahs_config = surahs_config
        self._worker = None
        self._results = []

        # Kaynak arama kelimeleri (proje > uygulama > config)
        self._source_keywords = detector.get_source_keywords(
            project.data.get("tafsirs", []), project.crossref_keywords()
        )
        # Kelime degisip yeni kelimeyle taranmadiysa ana pencere tarar
        self.needs_rescan = False

        self._setup_ui()
        self._fit_keyword_scroll()
        self._fit_initial_size()

        # Arka plan taramasinin sonuclari varsa hemen goster
        if initial_results:
            self._results = list(initial_results)
            self._populate()

    def results(self) -> list:
        return list(self._results)

    def _setup_ui(self):
        layout = QVBoxLayout(self)

        # Kaynak bazli anahtar kelime alanlari
        keyword_group = QGroupBox()
        keyword_layout = QFormLayout(keyword_group)
        self._keyword_inputs = {}

        for source_id, info in self._source_keywords.items():
            line_edit = QLineEdit(info["keyword"])
            line_edit.setPlaceholderText(tr.CROSSREF_KEYWORD_PLACEHOLDER)
            line_edit.setToolTip(tr.CROSSREF_KEYWORD_TOOLTIP)
            label = tr.CROSSREF_KEYWORD_LABEL.format(info["name"])
            line_edit.setAccessibleName(accessible_text(label))
            line_edit.editingFinished.connect(self._store_keywords)
            keyword_layout.addRow(label, line_edit)
            self._keyword_inputs[source_id] = line_edit

        # Cok kaynak varsa kelime grubu listeyi ezmesin: en cok birkac
        # satir gorunur, gerisi kaydirilir.
        keyword_scroll = QScrollArea()
        keyword_scroll.setObjectName("crossrefKeywordScroll")
        keyword_scroll.setWidgetResizable(True)
        keyword_scroll.setFrameShape(QScrollArea.Shape.NoFrame)
        keyword_group.setObjectName("crossrefKeywordGroup")
        # Kaydirma alani ve ic widget'i kendi (acik) zeminini boyamasin;
        # pencerenin tema zemini gorunsun, etiketler tema rengini alsin.
        keyword_scroll.setStyleSheet(
            "QScrollArea#crossrefKeywordScroll,"
            " QScrollArea#crossrefKeywordScroll > QWidget"
            " { background: transparent; }")
        keyword_scroll.viewport().setAutoFillBackground(False)
        keyword_scroll.setWidget(keyword_group)
        keyword_group.setAutoFillBackground(False)
        keyword_scroll.setSizePolicy(QSizePolicy.Policy.Preferred,
                                     QSizePolicy.Policy.Maximum)
        self._keyword_layout = keyword_layout
        self._keyword_group = keyword_group
        self._keyword_scroll = keyword_scroll
        layout.addWidget(keyword_scroll)

        # Genisletilmis tarama secenegi
        self._extended_scan_cb = QCheckBox(tr.CROSSREF_EXTENDED_SCAN)
        self._extended_scan_cb.setToolTip(tr.CROSSREF_EXTENDED_SCAN_TOOLTIP)
        layout.addWidget(self._extended_scan_cb)

        # Tara butonu
        scan_layout = QHBoxLayout()
        scan_layout.addStretch()
        self._scan_btn = QPushButton(tr.CROSSREF_SCAN)
        self._scan_btn.clicked.connect(self._start_scan)
        scan_layout.addWidget(self._scan_btn)
        layout.addLayout(scan_layout)

        # Progress
        self._progress_bar = QProgressBar()
        self._progress_bar.setVisible(False)
        layout.addWidget(self._progress_bar)

        self._status_label = QLabel("")
        layout.addWidget(self._status_label)

        # Sonuc tablosu
        self._result_tree = QTreeWidget()
        self._result_tree.setHeaderLabels([
            tr.CROSSREF_COL_LOCATION,
            tr.CROSSREF_COL_REF,
            tr.CROSSREF_COL_STATUS,
            "",  # Ekle/kaldir kolonu
            "",  # Yok say kolonu
        ])
        # Konum sutunu kalan yeri alir; digerleri icerige gore, boylece
        # dugme sutunlari kesilmez.
        header = self._result_tree.header()
        header.setStretchLastSection(False)
        header.setSectionResizeMode(0, QHeaderView.ResizeMode.Stretch)
        for col in range(1, 5):
            header.setSectionResizeMode(
                col, QHeaderView.ResizeMode.ResizeToContents)
        self._result_tree.setRootIsDecorated(False)
        self._result_tree.setMinimumHeight(self._min_tree_height())
        self._result_tree.setSizePolicy(QSizePolicy.Policy.Expanding,
                                        QSizePolicy.Policy.Expanding)
        self._result_tree.currentItemChanged.connect(self._on_item_selected)
        # Liste pencerenin buyuyen alani
        layout.addWidget(self._result_tree, 1)

        # Yok sayilanlari goster (geri almak icin)
        self._show_ignored_cb = QCheckBox(tr.CROSSREF_SHOW_IGNORED)
        self._show_ignored_cb.toggled.connect(self._apply_ignored_filter)
        layout.addWidget(self._show_ignored_cb)

        # Snippet onizleme
        self._snippet_view = QTextEdit()
        self._snippet_label = buddy_label(tr.CROSSREF_SNIPPET_LABEL, self._snippet_view)
        layout.addWidget(self._snippet_label)
        self._snippet_view.setReadOnly(True)
        self._snippet_view.setMaximumHeight(60)
        layout.addWidget(self._snippet_view)

        # Alt butonlar
        btn_layout = QHBoxLayout()
        btn_layout.addStretch()
        close_btn = QPushButton(tr.BTN_CLOSE)
        close_btn.clicked.connect(self.accept)
        btn_layout.addWidget(close_btn)
        layout.addLayout(btn_layout)

    def _fit_keyword_scroll(self):
        """Kelime alani en cok KEYWORD_VISIBLE_ROWS tam satir gostersin."""
        group = self._keyword_group
        layout = self._keyword_layout
        group.ensurePolished()
        for w in group.findChildren(QWidget):
            w.ensurePolished()
        layout.invalidate()
        n = layout.rowCount()
        hint = group.sizeHint().height()
        if n <= self.KEYWORD_VISIBLE_ROWS:
            height = hint
        else:
            spacing = layout.verticalSpacing()
            if spacing < 0:
                spacing = group.style().pixelMetric(
                    QStyle.PixelMetric.PM_LayoutVerticalSpacing, None, group)
            heights = []
            for r in range(n):
                h = 0
                for role in (QFormLayout.ItemRole.LabelRole,
                             QFormLayout.ItemRole.FieldRole):
                    item = layout.itemAt(r, role)
                    if item is not None:
                        h = max(h, item.sizeHint().height())
                heights.append(h)
            overhead = hint - sum(heights) - spacing * (n - 1)
            k = self.KEYWORD_VISIBLE_ROWS
            height = overhead + sum(heights[:k]) + spacing * (k - 1)
        scroll = self._keyword_scroll
        margins = scroll.contentsMargins()
        scroll.setMaximumHeight(height + margins.top() + margins.bottom())

    def showEvent(self, event):
        # Tema stili gosterimde uygulanir; olculer o zaman kesinlesir
        self._fit_keyword_scroll()
        super().showEvent(event)

    def _row_height(self) -> int:
        """Dugme iceren bir satirin yaklasik yuksekligi."""
        return max(QPushButton("X").sizeHint().height(),
                   self._result_tree.fontMetrics().height() + 8)

    def _min_tree_height(self) -> int:
        header_h = self._result_tree.header().sizeHint().height()
        frame = 2 * self._result_tree.frameWidth()
        return (header_h + self.MIN_VISIBLE_RESULT_ROWS * self._row_height()
                + frame)

    def _fit_initial_size(self):
        """Acilis boyutu icerigi sigdirsin ama ekrandan tasmasin."""
        width, height = self.INITIAL_SIZE
        screen = (self.parentWidget().screen() if self.parentWidget()
                  else self.screen())
        if screen is not None:
            avail = screen.availableGeometry()
            width = min(width, int(avail.width() * 0.9))
            height = min(height, int(avail.height() * 0.9))
        width = max(width, self.minimumWidth())
        height = max(height, self.minimumHeight(),
                     self.sizeHint().height())
        if screen is not None:
            height = min(height, avail.height())
        self.resize(width, height)

    def _get_surah_name(self, surah_no: int) -> str:
        for s in self._surahs_config:
            if s["no"] == surah_no:
                return s["name"]
        return f"Sure {surah_no}"

    def _on_item_selected(self, current, previous):
        """Secilen sonucun snippet onizlemesini goster."""
        if not current:
            self._snippet_view.clear()
            return
        ref = current.data(0, Qt.ItemDataRole.UserRole)
        # Baglam, kitap kunyesi ile ayet atfini ayirmaya yeter uzunlukta;
        # eski projelerde bos kalabilir, o zaman kisa parcaya dusulur.
        metin = (getattr(ref, "context", "") or ref.snippet) if ref else ""
        if metin:
            self._snippet_view.setPlainText(metin)
        else:
            self._snippet_view.clear()

    def _store_keywords(self) -> bool:
        """Kutulardaki kelimeleri projeye kaydet.

        Varsayilana esit kelime proje kaydi olarak tutulmaz ki uygulama
        ayari degisince proje de onu izlesin. Bos kutu o kaynagi kapatir.
        """
        changed = False
        for source_id, line_edit in self._keyword_inputs.items():
            text = line_edit.text().strip()
            default = self._source_keywords[source_id]["default"]
            value = None if text == default.strip() else text
            if self._project.set_crossref_keyword(source_id, value):
                changed = True
        if changed:
            self.needs_rescan = True
            self._save_project()
        return changed

    def _start_scan(self):
        """Taramayi baslat."""
        self._store_keywords()
        # Bos kutu da gecerli: o kaynak taranmaz
        overrides = {
            source_id: line_edit.text().strip()
            for source_id, line_edit in self._keyword_inputs.items()
        }

        if not any(overrides.values()):
            return

        # UI hazirla
        self._scan_btn.setEnabled(False)
        self._result_tree.clear()
        self._snippet_view.clear()
        self._progress_bar.setVisible(True)
        self._progress_bar.setValue(0)

        for line_edit in self._keyword_inputs.values():
            line_edit.setEnabled(False)

        # Genisletilmis tarama secenegini oku
        extended_scan = self._extended_scan_cb.isChecked()

        # Worker baslat
        self._worker = CrossRefWorker(
            self._detector,
            self._project.data.get("ayahs", []),
            self._project.data.get("tafsirs", []),
            overrides,
            ignored_checker=self._project.is_ignored,
            extended_scan=extended_scan,
        )
        self._worker.finished.connect(self._on_scan_finished)
        self._worker.start()

        self._timer = QTimer(self)
        self._timer.timeout.connect(self._poll_progress)
        self._timer.start(100)

    def _poll_progress(self):
        if not self._worker:
            return
        with self._worker.lock:
            scanned = self._worker.scanned
            total = self._worker.total
        if total > 0:
            self._progress_bar.setMaximum(total)
            self._progress_bar.setValue(scanned)
            self._status_label.setText(
                tr.CROSSREF_SCANNING.format(scanned, total)
            )

    def _on_scan_finished(self, results):
        self._timer.stop()
        self._progress_bar.setVisible(False)
        self._results = results
        self.needs_rescan = False

        self._scan_btn.setEnabled(True)
        for line_edit in self._keyword_inputs.values():
            line_edit.setEnabled(True)

        self._populate()
        self.results_changed.emit(list(self._results))

    def _ayah_in_project(self, surah: int, ayah: int) -> bool:
        return any(
            a["surah"] == surah and a["ayah"] == ayah
            for a in self._project.data.get("ayahs", [])
        )

    def _status_for(self, ref) -> str:
        if self._project.is_crossref_ignored(ref.ref_id):
            return tr.CROSSREF_STATUS_IGNORED
        return crossref_status_text(
            ref, self._ayah_in_project(ref.surah, ref.ref_ayah)
        )

    def _populate(self):
        """Sonuclari tabloya yaz."""
        self._result_tree.clear()
        self._snippet_view.clear()
        results = self._results

        if not results:
            self._status_label.setText(tr.CROSSREF_NO_RESULT)
            return

        for ref in results:
            surah_name = self._get_surah_name(ref.surah)
            location = f"{ref.tafsir_name} / {surah_name} / Ayet {ref.ayah}"
            ref_text = f"Ayet {ref.ref_ayah}"
            in_project = self._ayah_in_project(ref.surah, ref.ref_ayah)

            item = QTreeWidgetItem(
                [location, ref_text, self._status_for(ref), "", ""]
            )
            if getattr(ref, "suspicious", False):
                item.setToolTip(2, tr.CROSSREF_SUSPECT_REASONS.get(
                    ref.suspicion_reason, ref.suspicion_reason
                ))
            item.setData(0, Qt.ItemDataRole.UserRole, ref)
            self._result_tree.addTopLevelItem(item)

            # Toggle butonu ekle
            btn = QPushButton(
                tr.CROSSREF_REMOVE_AYAH if in_project
                else tr.CROSSREF_ADD_AYAH
            )
            btn.clicked.connect(
                lambda checked, r=ref, b=btn: self._toggle_ayah(r, b)
            )
            self._result_tree.setItemWidget(item, 3, btn)

            ignored = self._project.is_crossref_ignored(ref.ref_id)
            ign_btn = QPushButton(
                tr.CROSSREF_UNIGNORE if ignored else tr.CROSSREF_IGNORE
            )
            ign_btn.clicked.connect(
                lambda checked, r=ref: self._toggle_ignore(r)
            )
            self._result_tree.setItemWidget(item, 4, ign_btn)

        self._apply_ignored_filter()
        self._update_summary()

    def _update_summary(self):
        if not self._results:
            return
        total = len(self._results)
        ignored = sum(1 for r in self._results
                      if self._project.is_crossref_ignored(r.ref_id))
        unresolved = self._project.unresolved_crossref_count(self._results)
        if ignored:
            text = tr.CROSSREF_FOUND_WITH_IGNORED.format(
                total, total - ignored, ignored, unresolved)
        else:
            text = tr.CROSSREF_FOUND.format(total, unresolved)
        self._status_label.setText(text)

    def _apply_ignored_filter(self, *_):
        show = self._show_ignored_cb.isChecked()
        for i in range(self._result_tree.topLevelItemCount()):
            item = self._result_tree.topLevelItem(i)
            ref = item.data(0, Qt.ItemDataRole.UserRole)
            hidden = (not show and ref is not None
                      and self._project.is_crossref_ignored(ref.ref_id))
            item.setHidden(hidden)

    def _save_project(self):
        try:
            self._project.save()
        except (RuntimeError, OSError) as e:
            # Degisiklik bellekte kalir; ana pencere kapanista yeniden
            # kaydetmeyi dener
            self._project.modified = True
            msgbox.warning(self, tr.WARNING, str(e))

    def _toggle_ignore(self, ref):
        """Referansi yok say ya da yok saymayi geri al."""
        ignored = not self._project.is_crossref_ignored(ref.ref_id)
        self._project.set_crossref_ignored(ref.ref_id, ignored)
        self._save_project()
        for i in range(self._result_tree.topLevelItemCount()):
            item = self._result_tree.topLevelItem(i)
            if item.data(0, Qt.ItemDataRole.UserRole) is ref:
                item.setText(2, self._status_for(ref))
                btn = self._result_tree.itemWidget(item, 4)
                if btn:
                    btn.setText(
                        tr.CROSSREF_UNIGNORE if ignored
                        else tr.CROSSREF_IGNORE
                    )
                break
        self._apply_ignored_filter()
        self._update_summary()
        self.results_changed.emit(list(self._results))

    def _toggle_ayah(self, ref, button):
        """Ayeti projeye ekle/kaldir (toggle)."""
        # Ayet zaten projede mi?
        ayah_exists = any(
            a["surah"] == ref.surah and a["ayah"] == ref.ref_ayah
            for a in self._project.data.get("ayahs", [])
        )

        if ayah_exists:
            # Kaldır
            self._project.remove_ayahs([{
                "surah": ref.surah,
                "ayah": ref.ref_ayah
            }])

            # Ignore kayıtlarını da temizle
            for tid in self._project.data.get("tafsir_order", []):
                self._project.remove_ignore(
                    tid, ref.surah, ayahs=[ref.ref_ayah]
                )

            button.setText(tr.CROSSREF_ADD_AYAH)
        else:
            # Ekle
            self._project.add_ayahs([{
                "surah": ref.surah,
                "ayah": ref.ref_ayah
            }])

            # Referans veren tefsir dışındaki tüm tefsirlerde ignore et
            all_tafsirs = self._project.data.get("tafsir_order", [])
            for tid in all_tafsirs:
                if tid != ref.tafsir_id:
                    self._project.set_ignore(
                        tid, ref.surah, ayahs=[ref.ref_ayah]
                    )

            button.setText(tr.CROSSREF_REMOVE_AYAH)

        self._save_project()

        # Aynı ayete referans veren diğer butonları güncelle
        self._update_all_buttons_for_ayah(
            ref.surah, ref.ref_ayah, not ayah_exists
        )
        self._update_summary()
        self.results_changed.emit(list(self._results))

    def _update_all_buttons_for_ayah(self, surah: int, ayah: int,
                                      is_added: bool):
        """Aynı ayete referans veren tüm butonları güncelle."""
        for i in range(self._result_tree.topLevelItemCount()):
            item = self._result_tree.topLevelItem(i)
            ref = item.data(0, Qt.ItemDataRole.UserRole)
            if ref and ref.surah == surah and ref.ref_ayah == ayah:
                # Buton metnini güncelle
                btn = self._result_tree.itemWidget(item, 3)
                if btn:
                    btn.setText(
                        tr.CROSSREF_REMOVE_AYAH if is_added
                        else tr.CROSSREF_ADD_AYAH
                    )
                # Durum kolonunu güncelle (şüpheli işareti korunur)
                item.setText(2, self._status_for(ref))

    def done(self, result):
        """Kapat/Escape ile kapanmadan once calisan taramayi bekle.

        QThread calisirken dialog yok edilirse uygulama coker.
        """
        if self._worker and self._worker.isRunning():
            self._worker.wait()
        super().done(result)

    def closeEvent(self, event):
        if self._worker and self._worker.isRunning():
            self._worker.wait()
        super().closeEvent(event)
