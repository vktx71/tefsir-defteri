"""Capraz referans tespit dialogu."""

import threading

from PyQt6.QtCore import Qt, QThread, QTimer, pyqtSignal
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel, QLineEdit,
    QPushButton, QProgressBar, QTreeWidget, QTreeWidgetItem,
    QGroupBox, QFormLayout, QTextEdit, QCheckBox
)

from src.i18n import tr
from src.gui import msgbox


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

    def __init__(self, project, detector, surahs_config, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.CROSSREF_TITLE)
        self.setMinimumSize(650, 500)

        self._project = project
        self._detector = detector
        self._surahs_config = surahs_config
        self._worker = None
        self._results = []

        # Kaynak anahtar kelimeleri
        self._source_keywords = detector.get_source_keywords(
            project.data.get("tafsirs", [])
        )

        self._setup_ui()

    def _setup_ui(self):
        layout = QVBoxLayout(self)

        # Kaynak bazli anahtar kelime alanlari
        keyword_group = QGroupBox()
        keyword_layout = QFormLayout(keyword_group)
        self._keyword_inputs = {}

        for source_id, info in self._source_keywords.items():
            line_edit = QLineEdit(info["keyword"])
            label = tr.CROSSREF_KEYWORD_LABEL.format(info["name"])
            keyword_layout.addRow(label, line_edit)
            self._keyword_inputs[source_id] = line_edit

        layout.addWidget(keyword_group)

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
        ])
        self._result_tree.setColumnWidth(0, 280)
        self._result_tree.setColumnWidth(1, 120)
        self._result_tree.currentItemChanged.connect(self._on_item_selected)
        layout.addWidget(self._result_tree)

        # Snippet onizleme
        self._snippet_label = QLabel(tr.CROSSREF_SNIPPET_LABEL)
        layout.addWidget(self._snippet_label)
        self._snippet_view = QTextEdit()
        self._snippet_view.setReadOnly(True)
        self._snippet_view.setMaximumHeight(60)
        layout.addWidget(self._snippet_view)

        # Alt butonlar
        btn_layout = QHBoxLayout()
        self._add_btn = QPushButton(tr.CROSSREF_ADD_SELECTED)
        self._add_btn.clicked.connect(self._add_selected)
        self._add_btn.setEnabled(False)
        btn_layout.addWidget(self._add_btn)
        btn_layout.addStretch()
        close_btn = QPushButton(tr.BTN_CANCEL)
        close_btn.clicked.connect(self.reject)
        btn_layout.addWidget(close_btn)
        layout.addLayout(btn_layout)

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
        if ref and ref.snippet:
            self._snippet_view.setPlainText(ref.snippet)
        else:
            self._snippet_view.clear()

    def _start_scan(self):
        """Taramayi baslat."""
        # Anahtar kelimeleri oku
        overrides = {}
        for source_id, line_edit in self._keyword_inputs.items():
            text = line_edit.text().strip()
            if text:
                overrides[source_id] = text

        if not any(overrides.values()):
            return

        # UI hazirla
        self._scan_btn.setEnabled(False)
        self._add_btn.setEnabled(False)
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

        self._scan_btn.setEnabled(True)
        for line_edit in self._keyword_inputs.values():
            line_edit.setEnabled(True)

        if not results:
            self._status_label.setText(tr.CROSSREF_NO_RESULT)
            return

        # Sonuclari tabloya ekle
        missing_count = 0
        for ref in results:
            surah_name = self._get_surah_name(ref.surah)
            location = f"{ref.tafsir_name} / {surah_name} / Ayet {ref.ayah}"
            ref_text = f"Ayet {ref.ref_ayah}"

            if ref.in_project:
                status = tr.CROSSREF_STATUS_EXISTS
            else:
                status = tr.CROSSREF_STATUS_MISSING
                missing_count += 1

            item = QTreeWidgetItem([location, ref_text, status])
            item.setData(0, Qt.ItemDataRole.UserRole, ref)

            if not ref.in_project:
                item.setCheckState(0, Qt.CheckState.Checked)

            self._result_tree.addTopLevelItem(item)

        self._status_label.setText(
            tr.CROSSREF_FOUND.format(len(results), missing_count)
        )
        self._add_btn.setEnabled(missing_count > 0)

    def _add_selected(self):
        """Secilen referans ayetlerini projeye ekle."""
        to_add = []
        # {(surah, ayah): set(tafsir_ids)} - hangi tefsirlerden referans geldi
        ref_sources = {}

        for i in range(self._result_tree.topLevelItemCount()):
            item = self._result_tree.topLevelItem(i)
            if item.checkState(0) != Qt.CheckState.Checked:
                continue
            ref = item.data(0, Qt.ItemDataRole.UserRole)
            if ref.in_project:
                continue
            key = (ref.surah, ref.ref_ayah)
            to_add.append({"surah": ref.surah, "ayah": ref.ref_ayah})
            if key not in ref_sources:
                ref_sources[key] = set()
            ref_sources[key].add(ref.tafsir_id)

        if not to_add:
            return

        # Tekrarlari kaldir
        unique = {}
        for a in to_add:
            unique[(a["surah"], a["ayah"])] = a
        to_add = list(unique.values())

        # Projeye ekle
        self._project.add_ayahs(to_add)

        # Kullaniciya sor: diger tefsirlerde yoksayalim mi?
        if msgbox.question(
            self, tr.CROSSREF_TITLE, tr.CROSSREF_IGNORE_EXCEPT_ASK
        ):
            all_tafsirs = self._project.data.get("tafsir_order", [])
            for (surah, ayah), source_tafsirs in ref_sources.items():
                for tid in all_tafsirs:
                    if tid not in source_tafsirs:
                        self._project.set_ignore(
                            tid, surah, ayahs=[ayah]
                        )

        self._project.save()

        msgbox.information(
            self, tr.CROSSREF_TITLE,
            tr.CROSSREF_ADDED.format(len(to_add))
        )

        self.accept()

    def closeEvent(self, event):
        if self._worker and self._worker.isRunning():
            self._worker.wait()
        super().closeEvent(event)
