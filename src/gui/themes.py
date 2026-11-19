"""Acik ve Koyu tema tanimlari."""


DARK_THEME = """
QMainWindow, QDialog {
    background-color: #1e1e2e;
    color: #cdd6f4;
}
QMenuBar {
    background-color: #181825;
    color: #cdd6f4;
    border-bottom: 1px solid #313244;
}
QMenuBar::item:selected {
    background-color: #313244;
}
QMenu {
    background-color: #1e1e2e;
    color: #cdd6f4;
    border: 1px solid #313244;
    padding: 6px 4px;
}
QMenu::item {
    padding: 8px 32px 8px 24px;
    margin: 2px 4px;
    border-radius: 4px;
}
QMenu::item:selected {
    background-color: #313244;
}
QMenu::indicator {
    width: 16px;
    height: 16px;
    margin-left: 8px;
}
QMenu::separator {
    height: 1px;
    background-color: #313244;
    margin: 6px 12px;
}
QTreeWidget, QTreeView {
    background-color: #181825;
    color: #cdd6f4;
    border: 1px solid #313244;
    alternate-background-color: #1e1e2e;
}
QTreeWidget::item:selected, QTreeView::item:selected {
    background-color: #313244;
    color: #cdd6f4;
}
QTreeWidget::item:hover, QTreeView::item:hover {
    background-color: #28283d;
}
QTabWidget::pane {
    border: 1px solid #313244;
    background-color: #1e1e2e;
}
QTabBar::tab {
    background-color: #181825;
    color: #a6adc8;
    padding: 6px 16px;
    border: 1px solid #313244;
    border-bottom: none;
    min-width: 80px;
}
QTabBar::tab:selected {
    background-color: #1e1e2e;
    color: #cdd6f4;
    border-bottom: 2px solid #89b4fa;
}
QTabBar::tab:hover {
    background-color: #28283d;
}
QToolBar {
    background-color: #181825;
    border: none;
    spacing: 4px;
    padding: 2px;
}
QToolButton {
    background-color: transparent;
    color: #cdd6f4;
    border: none;
    padding: 4px;
    border-radius: 4px;
}
QToolButton:hover {
    background-color: #313244;
}
QToolButton:pressed {
    background-color: #45475a;
}
QPushButton {
    background-color: #313244;
    color: #cdd6f4;
    border: 1px solid #45475a;
    padding: 6px 16px;
    border-radius: 4px;
    min-width: 80px;
}
QPushButton:hover {
    background-color: #45475a;
}
QPushButton:pressed {
    background-color: #585b70;
}
QPushButton:disabled {
    background-color: #1e1e2e;
    color: #585b70;
}
QLineEdit, QTextEdit, QPlainTextEdit {
    background-color: #181825;
    color: #cdd6f4;
    border: 1px solid #313244;
    padding: 4px;
    border-radius: 4px;
}
QLineEdit:focus, QTextEdit:focus, QPlainTextEdit:focus {
    border: 1px solid #89b4fa;
}
QComboBox {
    background-color: #181825;
    color: #cdd6f4;
    border: 1px solid #313244;
    padding: 4px 8px;
    border-radius: 4px;
}
QComboBox::drop-down {
    border: none;
}
QComboBox QAbstractItemView {
    background-color: #1e1e2e;
    color: #cdd6f4;
    border: 1px solid #313244;
    selection-background-color: #313244;
}
QGroupBox {
    color: #cdd6f4;
    border: 1px solid #313244;
    border-radius: 4px;
    margin-top: 8px;
    padding-top: 16px;
}
QGroupBox::title {
    subcontrol-origin: margin;
    padding: 0 4px;
}
QCheckBox, QRadioButton {
    color: #cdd6f4;
    spacing: 8px;
}
QCheckBox::indicator, QRadioButton::indicator {
    width: 16px;
    height: 16px;
}
QProgressBar {
    background-color: #181825;
    border: 1px solid #313244;
    border-radius: 4px;
    text-align: center;
    color: #cdd6f4;
}
QProgressBar::chunk {
    background-color: #89b4fa;
    border-radius: 3px;
}
QStatusBar {
    background-color: #181825;
    color: #a6adc8;
    border-top: 1px solid #313244;
}
QSplitter::handle {
    background-color: #313244;
}
QScrollBar:vertical {
    background-color: #181825;
    width: 10px;
    border: none;
}
QScrollBar::handle:vertical {
    background-color: #45475a;
    border-radius: 5px;
    min-height: 20px;
}
QScrollBar::handle:vertical:hover {
    background-color: #585b70;
}
QScrollBar::add-line:vertical, QScrollBar::sub-line:vertical {
    height: 0;
}
QScrollBar:horizontal {
    background-color: #181825;
    height: 10px;
    border: none;
}
QScrollBar::handle:horizontal {
    background-color: #45475a;
    border-radius: 5px;
    min-width: 20px;
}
QScrollBar::handle:horizontal:hover {
    background-color: #585b70;
}
QScrollBar::add-line:horizontal, QScrollBar::sub-line:horizontal {
    width: 0;
}
QLabel {
    color: #cdd6f4;
}
QSpinBox {
    background-color: #181825;
    color: #cdd6f4;
    border: 1px solid #313244;
    padding: 4px;
    border-radius: 4px;
}
QListWidget {
    background-color: #181825;
    color: #cdd6f4;
    border: 1px solid #313244;
}
QListWidget::item:selected {
    background-color: #313244;
}
QListWidget::item:hover {
    background-color: #28283d;
}
QHeaderView::section {
    background-color: #181825;
    color: #cdd6f4;
    border: 1px solid #313244;
    padding: 4px;
}
QWizard {
    background-color: #1e1e2e;
}
QWizardPage {
    background-color: #1e1e2e;
    color: #cdd6f4;
}
"""


LIGHT_THEME = """
QMainWindow, QDialog {
    background-color: #eff1f5;
    color: #4c4f69;
}
QMenuBar {
    background-color: #e6e9ef;
    color: #4c4f69;
    border-bottom: 1px solid #ccd0da;
}
QMenuBar::item:selected {
    background-color: #ccd0da;
}
QMenu {
    background-color: #eff1f5;
    color: #4c4f69;
    border: 1px solid #ccd0da;
    padding: 6px 4px;
}
QMenu::item {
    padding: 8px 32px 8px 24px;
    margin: 2px 4px;
    border-radius: 4px;
}
QMenu::item:selected {
    background-color: #ccd0da;
}
QMenu::indicator {
    width: 16px;
    height: 16px;
    margin-left: 8px;
}
QMenu::separator {
    height: 1px;
    background-color: #ccd0da;
    margin: 6px 12px;
}
QTreeWidget, QTreeView {
    background-color: #e6e9ef;
    color: #4c4f69;
    border: 1px solid #ccd0da;
    alternate-background-color: #eff1f5;
}
QTreeWidget::item:selected, QTreeView::item:selected {
    background-color: #ccd0da;
    color: #4c4f69;
}
QTabWidget::pane {
    border: 1px solid #ccd0da;
    background-color: #eff1f5;
}
QTabBar::tab {
    background-color: #e6e9ef;
    color: #6c6f85;
    padding: 6px 16px;
    border: 1px solid #ccd0da;
    border-bottom: none;
    min-width: 80px;
}
QTabBar::tab:selected {
    background-color: #eff1f5;
    color: #4c4f69;
    border-bottom: 2px solid #1e66f5;
}
QToolBar {
    background-color: #e6e9ef;
    border: none;
    spacing: 4px;
    padding: 2px;
}
QToolButton {
    background-color: transparent;
    color: #4c4f69;
    border: none;
    padding: 4px;
    border-radius: 4px;
}
QToolButton:hover {
    background-color: #ccd0da;
}
QPushButton {
    background-color: #ccd0da;
    color: #4c4f69;
    border: 1px solid #bcc0cc;
    padding: 6px 16px;
    border-radius: 4px;
    min-width: 80px;
}
QPushButton:hover {
    background-color: #bcc0cc;
}
QPushButton:disabled {
    background-color: #e6e9ef;
    color: #9ca0b0;
}
QLineEdit, QTextEdit, QPlainTextEdit {
    background-color: #e6e9ef;
    color: #4c4f69;
    border: 1px solid #ccd0da;
    padding: 4px;
    border-radius: 4px;
}
QLineEdit:focus, QTextEdit:focus, QPlainTextEdit:focus {
    border: 1px solid #1e66f5;
}
QComboBox {
    background-color: #e6e9ef;
    color: #4c4f69;
    border: 1px solid #ccd0da;
    padding: 4px 8px;
    border-radius: 4px;
}
QComboBox QAbstractItemView {
    background-color: #eff1f5;
    color: #4c4f69;
    border: 1px solid #ccd0da;
    selection-background-color: #ccd0da;
}
QGroupBox {
    color: #4c4f69;
    border: 1px solid #ccd0da;
    border-radius: 4px;
    margin-top: 8px;
    padding-top: 16px;
}
QCheckBox, QRadioButton {
    color: #4c4f69;
    spacing: 8px;
}
QProgressBar {
    background-color: #e6e9ef;
    border: 1px solid #ccd0da;
    border-radius: 4px;
    text-align: center;
    color: #4c4f69;
}
QProgressBar::chunk {
    background-color: #1e66f5;
    border-radius: 3px;
}
QStatusBar {
    background-color: #e6e9ef;
    color: #6c6f85;
    border-top: 1px solid #ccd0da;
}
QSplitter::handle {
    background-color: #ccd0da;
}
QScrollBar:vertical {
    background-color: #e6e9ef;
    width: 10px;
    border: none;
}
QScrollBar::handle:vertical {
    background-color: #bcc0cc;
    border-radius: 5px;
    min-height: 20px;
}
QScrollBar::add-line:vertical, QScrollBar::sub-line:vertical {
    height: 0;
}
QScrollBar:horizontal {
    background-color: #e6e9ef;
    height: 10px;
    border: none;
}
QScrollBar::handle:horizontal {
    background-color: #bcc0cc;
    border-radius: 5px;
    min-width: 20px;
}
QScrollBar::add-line:horizontal, QScrollBar::sub-line:horizontal {
    width: 0;
}
QLabel {
    color: #4c4f69;
}
QSpinBox {
    background-color: #e6e9ef;
    color: #4c4f69;
    border: 1px solid #ccd0da;
    padding: 4px;
    border-radius: 4px;
}
QListWidget {
    background-color: #e6e9ef;
    color: #4c4f69;
    border: 1px solid #ccd0da;
}
QListWidget::item:selected {
    background-color: #ccd0da;
}
QHeaderView::section {
    background-color: #e6e9ef;
    color: #4c4f69;
    border: 1px solid #ccd0da;
    padding: 4px;
}
QWizard {
    background-color: #eff1f5;
}
QWizardPage {
    background-color: #eff1f5;
    color: #4c4f69;
}
"""


DARK_WEBVIEW_CSS = """
body {
    background-color: #1e1e2e;
    color: #cdd6f4;
    font-family: Georgia, serif;
    line-height: 1.8;
    padding: 16px;
    margin: 0;
}
a { color: #89b4fa; }
[lang="ar"], [dir="rtl"] {
    direction: rtl;
    text-align: right;
    font-family: "Amiri", "Scheherazade New", "Noto Naskh Arabic", "Traditional Arabic", serif;
    font-size: 1.2em;
    line-height: 2;
}
"""


LIGHT_WEBVIEW_CSS = """
body {
    background-color: #eff1f5;
    color: #4c4f69;
    font-family: Georgia, serif;
    line-height: 1.8;
    padding: 16px;
    margin: 0;
}
a { color: #1e66f5; }
[lang="ar"], [dir="rtl"] {
    direction: rtl;
    text-align: right;
    font-family: "Amiri", "Scheherazade New", "Noto Naskh Arabic", "Traditional Arabic", serif;
    font-size: 1.2em;
    line-height: 2;
}
"""


def get_theme_stylesheet(theme: str) -> str:
    """Tema adina gore stylesheet dondur."""
    if theme == "dark":
        return DARK_THEME
    return LIGHT_THEME


def get_webview_css(theme: str) -> str:
    """WebView icin tema CSS'i."""
    if theme == "dark":
        return _webview_font_faces() + DARK_WEBVIEW_CSS
    return _webview_font_faces() + LIGHT_WEBVIEW_CSS


def _webview_font_faces() -> str:
    """Önizleme için gömülü Amiri; sistemde yoksa da nesih görünsün."""
    from src.utils.fonts import font_face_css, scheme_url

    return font_face_css(scheme_url)
