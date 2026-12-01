"""Export dialogu."""

from pathlib import Path

from PyQt6.QtCore import Qt, QThread, pyqtSignal
from PyQt6.QtWidgets import (
    QWidget,
    QDialog, QVBoxLayout, QHBoxLayout, QLabel,
    QComboBox, QPushButton, QFileDialog, QMessageBox,
    QProgressBar, QCheckBox
)

from src.i18n import tr
from src.gui.a11y import buddy_label, accessible_text
from src.gui import msgbox
from src.gui.cache_check_dialog import CacheCheckDialog
from src.utils.file_utils import OutputFileLockedError, open_file_manager
from src.utils.path_utils import project_exports_dir, safe_output_path


class ExportWorker(QThread):
    """Arka planda export yapan is parcacigi."""

    progress = pyqtSignal(int, str)  # yuzde, durum mesaji
    finished = pyqtSignal(bool, str)  # basari, hata mesaji

    def __init__(self, exporter, project, output_path,
                 content_list, cover_path, options=None):
        super().__init__()
        self._options = dict(options or {})
        # Hata iletisi kullaniciya oldugu gibi gosterilecekse True
        # (ornegin cikti dosyasi baska programda acik)
        self.user_message = False
        self._exporter = exporter
        self._project = project
        self._output_path = output_path
        self._content_list = content_list
        self._cover_path = cover_path

    def run(self):
        try:
            self.progress.emit(10, tr.EXPORT_STEP_PREPARING)

            self.progress.emit(30, tr.EXPORT_STEP_PROCESSING)

            success = self._exporter.export(
                self._project, self._output_path,
                content_list=self._content_list,
                cover_path=self._cover_path,
                progress_callback=self._on_progress,
                **self._options
            )

            self.progress.emit(100, tr.EXPORT_COMPLETE)
            self.finished.emit(success, "")

        except OutputFileLockedError as e:
            self.user_message = True
            self.finished.emit(False, str(e))
        except Exception as e:
            self.finished.emit(False, str(e))

    def _on_progress(self, percent, message):
        # 30-90 arasi exporter ilerlemesi
        actual = 30 + int(percent * 0.6)
        self.progress.emit(actual, message)


class ExportDialog(QDialog):
    """Disa aktarma format secim dialogu."""

    def __init__(self, project, export_manager,
                 tefsirs_config: dict, surahs_config: list,
                 initial_format: str = None,
                 parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.EXPORT_TITLE)
        self.setMinimumWidth(400)

        self._project = project
        self._export_manager = export_manager
        self._tefsirs_config = tefsirs_config
        self._surahs_config = surahs_config
        self._initial_format = initial_format
        self._worker = None

        layout = QVBoxLayout(self)

        # Format secimi
        format_layout = QHBoxLayout()
        self.format_combo = QComboBox()
        format_layout.addWidget(buddy_label(tr.EXPORT_FORMAT, self.format_combo))
        self.format_combo.addItem("EPUB", "epub")
        self.format_combo.addItem("PDF", "pdf")
        self.format_combo.addItem("HTML", "html")

        # Baslangic formati veya son kullanilan format
        target_format = initial_format
        if not target_format:
            target_format = self._project.data.get(
                "export_settings", {}
            ).get("last_format", "epub")

        for i in range(self.format_combo.count()):
            if self.format_combo.itemData(i) == target_format:
                self.format_combo.setCurrentIndex(i)
                break

        format_layout.addWidget(self.format_combo)
        layout.addLayout(format_layout)

        # PDF temasi (yalniz PDF seciliyken gorunur)
        from src.exporters.pdf_exporter import default_pdf_theme
        self.pdf_theme_combo = QComboBox()
        self.pdf_theme_combo.addItem(tr.PDF_THEME_LIGHT, "light")
        self.pdf_theme_combo.addItem(tr.PDF_THEME_DARK, "dark")
        self.pdf_theme_combo.addItem(tr.PDF_THEME_BOTH, "both")
        idx = self.pdf_theme_combo.findData(default_pdf_theme())
        self.pdf_theme_combo.setCurrentIndex(max(idx, 0))
        self._pdf_theme_row = QWidget()
        theme_layout = QHBoxLayout(self._pdf_theme_row)
        theme_layout.setContentsMargins(0, 0, 0, 0)
        theme_layout.addWidget(
            buddy_label(tr.PDF_THEME_LABEL, self.pdf_theme_combo))
        theme_layout.addWidget(self.pdf_theme_combo)
        layout.addWidget(self._pdf_theme_row)
        self.format_combo.currentIndexChanged.connect(
            self._update_pdf_theme_visibility)
        self._update_pdf_theme_visibility()

        # Gruplu ayetlerde tekrar eden metni birlestir
        self.merge_check = QCheckBox(tr.EXPORT_MERGE_REPEATS)
        self.merge_check.setChecked(True)
        self.merge_check.setToolTip(tr.EXPORT_MERGE_REPEATS_TIP)
        layout.addWidget(self.merge_check)

        # Progress bar
        self.progress_bar = QProgressBar()
        self.progress_bar.setMinimum(0)
        self.progress_bar.setMaximum(100)
        self.progress_bar.setValue(0)
        self.progress_bar.setVisible(False)
        layout.addWidget(self.progress_bar)

        # Durum etiketi
        self.status_label = QLabel("")
        self.status_label.setVisible(False)
        layout.addWidget(self.status_label)

        layout.addStretch()

        # Butonlar
        btn_layout = QHBoxLayout()
        btn_layout.addStretch()
        self.export_btn = QPushButton(tr.EXPORT_TITLE)
        self.export_btn.clicked.connect(self._do_export)
        self.cancel_btn = QPushButton(tr.BTN_CANCEL)
        self.cancel_btn.clicked.connect(self.reject)
        btn_layout.addWidget(self.export_btn)
        btn_layout.addWidget(self.cancel_btn)
        layout.addLayout(btn_layout)

    def _do_export(self):
        """Disa aktarma islemini baslat."""
        # Arka plan indirme kontrolü
        main_win = self.parent()
        if main_win and hasattr(main_win, '_bg_download_manager'):
            bg_dl = main_win._bg_download_manager
            if bg_dl.is_active():
                # İndirme devam ediyor - kuyruğa al
                progress = bg_dl.get_progress()
                remaining = progress.get("remaining", 0)

                # Kullanıcıya sor
                reply = msgbox.question(
                    self,
                    tr.EXPORT_QUEUE_TITLE,
                    tr.EXPORT_QUEUE_MESSAGE.format(remaining)
                )

                if not reply:
                    return  # İptal

                # Kuyruktaki dışa aktarma açık proje nesnesini izlemez:
                # arada başka proje açılır ya da kapatılırsa kitap yanlış
                # projeden, yanlış dizine üretilmesin. Projenin bu anki
                # bağımsız kopyası kullanılır.
                self._detach_project()

                # Export'u kuyruğa al
                bg_dl.queue_export(self._start_export)

                # Status widget'ına bildir
                if hasattr(main_win, '_download_status_widget'):
                    main_win._download_status_widget.show_queued_export()

                # Dialog'u kapat
                self.accept()
                return

        # İndirme yok veya tamamlandı, normal export
        self._start_export()

    def _detach_project(self):
        """Dışa aktarmayı projenin o anki bağımsız kopyasına bağla."""
        import copy
        from src.core.exporter import ExportManager
        from src.core.project import Project

        snapshot = Project()
        snapshot.adopt(self._project)
        snapshot.data = copy.deepcopy(self._project.data)
        manager = ExportManager(snapshot, self._export_manager.cache)
        manager._exporters = dict(self._export_manager._exporters)
        self._project = snapshot
        self._export_manager = manager
        # Kopya diske yazilmaz; asil proje nesnesinin kaydini ezmesin
        self._detached = True

    def _update_pdf_theme_visibility(self, *_):
        self._pdf_theme_row.setVisible(
            self.format_combo.currentData() == "pdf")

    def _start_export(self):
        """Export işlemini başlat (gerçek export kodu)."""
        # Eksik onbellek kontrolu
        if not self._check_missing_before_export():
            return

        format_name = self.format_combo.currentData()
        exporter = self._export_manager.get_exporter(format_name)

        if not exporter:
            msgbox.warning(
                self, tr.EXPORT_TITLE,
                tr.EXPORT_ERROR.format(tr.EXPORT_ERR_FORMAT_NOT_FOUND)
            )
            return

        # Kuyruktan çağrıldıysa pencere kapanmıştır; ilerleme ve sorular
        # görünsün diye yeniden gösterilir
        if not self.isVisible():
            self.show()

        # UI'yi export moduna al
        self.format_combo.setEnabled(False)
        self.pdf_theme_combo.setEnabled(False)
        self.export_btn.setEnabled(False)
        self.progress_bar.setVisible(True)
        self.progress_bar.setValue(0)
        self.status_label.setVisible(True)
        self.status_label.setText(tr.EXPORT_STEP_PREPARING)

        project_dir = self._project.project_dir
        try:
            exports_dir = project_exports_dir(project_dir)
        except (RuntimeError, OSError) as e:
            msgbox.warning(self, tr.EXPORT_TITLE, tr.EXPORT_ERROR.format(e))
            self.format_combo.setEnabled(True)
            self.pdf_theme_combo.setEnabled(True)
            self.export_btn.setEnabled(True)
            self.progress_bar.setVisible(False)
            self.status_label.setVisible(False)
            return
        output_path = safe_output_path(
            exports_dir,
            self._project.name,
            exporter.file_extension,
            fallback=Path(project_dir).name,
        )

        options = {}
        targets = [output_path]
        if format_name == "pdf":
            from src.exporters.pdf_exporter import pdf_theme_outputs
            options["pdf_theme"] = self.pdf_theme_combo.currentData()
            targets = [p for p, _ in pdf_theme_outputs(
                output_path, options["pdf_theme"])]
        existing = [p for p in targets if p.exists()]
        # Dosya gezgini uretilen ilk dosyayi gostersin
        shown_path = targets[0]

        # Hedef dosya varsa kullaniciya sor; Hayir derse vazgec
        if existing and not msgbox.question(
            self, tr.EXPORT_OVERWRITE_TITLE,
            tr.EXPORT_OVERWRITE_QUESTION.format(
                "\n".join(str(p) for p in existing)),
            default_no=True
        ):
            self.format_combo.setEnabled(True)
            self.pdf_theme_combo.setEnabled(True)
            self.export_btn.setEnabled(True)
            self.progress_bar.setVisible(False)
            self.status_label.setVisible(False)
            return

        # Kapak yolu (proje dizinine kapsamlanmış)
        cover_path = self._project.cover_path()

        # Icerik listesini olustur
        content_list = self._export_manager.build_ordered_content(
            self._tefsirs_config,
            self._surahs_config,
            merge_repeats=self.merge_check.isChecked()
        )

        # Worker baslat
        self._worker = ExportWorker(
            exporter, self._project, output_path,
            content_list, cover_path, options
        )
        self._worker.progress.connect(self._on_progress)
        self._worker.finished.connect(
            lambda success, error: self._on_finished(
                success, error, format_name, shown_path
            )
        )
        self._worker.start()

    def _on_progress(self, percent, message):
        self.progress_bar.setValue(percent)
        self.status_label.setText(message)

    def _on_finished(self, success, error, format_name, output_path):
        if success and getattr(self, "_detached", False):
            open_file_manager(output_path)
            self.accept()
        elif success:
            # Son formati kaydet
            self._project.data.setdefault(
                "export_settings", {}
            )["last_format"] = format_name
            try:
                self._project.save()
            except (RuntimeError, OSError):
                # Kitap uretildi; yalniz son bicim tercihi yazilamadi.
                # Proje degismis kalir, sonraki kayitta yazilir.
                self._project.modified = True

            # Dosya gezginini ac
            open_file_manager(output_path)
            self.accept()
        else:
            self.progress_bar.setVisible(False)
            self.status_label.setVisible(False)
            self.format_combo.setEnabled(True)
            self.pdf_theme_combo.setEnabled(True)
            self.export_btn.setEnabled(True)

            if error and getattr(self._worker, "user_message", False):
                # Cikti dosyasi acik: hata degil, kullanicinin cozebilecegi
                # bir durum; ileti oldugu gibi gosterilir
                msgbox.warning(self, tr.EXPORT_TITLE, error)
                return
            msgbox.warning(
                self, tr.EXPORT_TITLE,
                tr.EXPORT_ERROR.format(error or tr.EXPORT_ERR_UNKNOWN)
            )

    def _check_missing_before_export(self) -> bool:
        """Export oncesi eksik onbellek kontrolu. True ise devam et."""
        main_win = self.parent()
        if not main_win:
            return True

        cache = getattr(main_win, '_cache', None)
        dl_manager = getattr(main_win, '_download_manager', None)
        if not cache or not dl_manager:
            return True

        items = dl_manager.prepare_download_list(
            self._project.data.get("ayahs", []),
            self._project.data.get("tafsirs", []),
            self._tefsirs_config
        )
        if not items:
            return True

        check_dialog = CacheCheckDialog(items, cache, self)
        check_dialog.exec()
        missing = check_dialog.get_missing()

        if not missing:
            return True

        from src.gui.download_dialog import DownloadDialog
        dl_dialog = DownloadDialog(dl_manager, missing, self)
        # Kullanici indirmeyi iptal ettiyse (Iptal ya da Escape) kitap
        # uretilmez; eksik icerikle onceki tam kitabin yerine yazilmasin
        return dl_dialog.exec() == DownloadDialog.DialogCode.Accepted

    def done(self, result):
        """Kapanmadan once calisan worker'i bekle.

        QThread calisirken dialog yok edilirse uygulama coker. Export
        iptal edilemez ama yerel ve kisa surdugunden beklemek guvenlidir.
        """
        if self._worker and self._worker.isRunning():
            self._worker.wait()
        super().done(result)

    def closeEvent(self, event):
        if self._worker and self._worker.isRunning():
            self._worker.wait()
        super().closeEvent(event)
