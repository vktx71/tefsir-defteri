"""CLI testleri."""

import pytest

from src.cli import create_parser


class TestCLIParser:
    def test_version_flag(self):
        parser = create_parser()
        with pytest.raises(SystemExit) as exc_info:
            parser.parse_args(["--version"])
        assert exc_info.value.code == 0

    def test_new_command(self):
        parser = create_parser()
        args = parser.parse_args([
            "new",
            "--name", "Test Proje",
            "--surah", "1",
            "--ayahs", "*",
            "--tafsirs", "001-001,001-012"
        ])
        assert args.command == "new"
        assert args.name == "Test Proje"
        assert args.surah == 1
        assert args.ayahs == "*"
        assert args.tafsirs == "001-001,001-012"

    def test_export_command(self):
        parser = create_parser()
        args = parser.parse_args([
            "export",
            "--project", "/path/to/project.tdp",
            "--format", "epub"
        ])
        assert args.command == "export"
        assert args.format == "epub"

    def test_cache_info(self):
        parser = create_parser()
        args = parser.parse_args(["cache", "--info"])
        assert args.command == "cache"
        assert args.info is True

    def test_cache_clear(self):
        parser = create_parser()
        args = parser.parse_args(["cache", "--clear"])
        assert args.command == "cache"
        assert args.clear is True

    def test_cache_all(self):
        parser = create_parser()
        args = parser.parse_args(["cache", "--all"])
        assert args.command == "cache"
        assert args.all is True

    def test_cli_flag(self):
        parser = create_parser()
        args = parser.parse_args(["--cli"])
        assert args.cli is True

    def test_no_command(self):
        parser = create_parser()
        args = parser.parse_args([])
        assert args.command is None
        assert args.cli is False
