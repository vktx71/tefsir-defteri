"""Windows paket kimliği; dosya yolu ya da ortam değişkeni tahminine dayanmaz."""

import ctypes
import platform


def is_msix_package() -> bool:
    """Geçerli işlem Windows paket kimliğiyle (MSIX/AppX) çalışıyor mu?"""
    if platform.system() != "Windows":
        return False
    try:
        get_name = ctypes.WinDLL("kernel32", use_last_error=True).GetCurrentPackageFullName
        get_name.argtypes = [ctypes.POINTER(ctypes.c_uint32), ctypes.c_wchar_p]
        get_name.restype = ctypes.c_int32
        length = ctypes.c_uint32(0)
        # Kimlik varsa boş tampon için ERROR_INSUFFICIENT_BUFFER (122),
        # yoksa APPMODEL_ERROR_NO_PACKAGE (15700) döner. Adın kendisi gerekmez.
        return get_name(ctypes.byref(length), None) in (0, 122)
    except (AttributeError, OSError):
        # Eski Windows/API bulunamaması klasik kurulumu engellemez.
        return False
