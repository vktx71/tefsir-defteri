"""Ağ istekleri için güvenlik denetimleri.

Kaynak içeriğinden gelen iframe ve yönlendirme adreslerinin
yerel ağa, loopback'e veya bulut metadata uçlarına istek attırmasını
engeller; yanıt boyutunu sınırlar.
"""

import ipaddress
import socket
from urllib.parse import urlparse

import requests

# Tek bir yanıt için kabul edilen azami boyut
MAX_RESPONSE_BYTES = 10 * 1024 * 1024

# Yönlendirme zincirinde izlenecek azami adım
MAX_REDIRECTS = 5

ALLOWED_SCHEMES = ("http", "https")
ALLOWED_PORTS = (80, 443)


class BlockedRequestError(Exception):
    """İstek güvenlik denetiminden geçemedi."""


class RequestCancelledError(BlockedRequestError):
    """İstek gövdesi okunurken iptal edildi.

    BlockedRequestError'dan türer; böylece çağıranların kalıcı hata
    dalı yeniden deneme yapmadan işlemi bırakır.
    """


def _is_blocked_ip(ip: ipaddress._BaseAddress) -> bool:
    """Yerel ağ ve özel amaçlı adres aralıklarını reddet."""
    return (
        ip.is_private
        or ip.is_loopback
        or ip.is_link_local
        or ip.is_multicast
        or ip.is_reserved
        or ip.is_unspecified
        or not ip.is_global
    )


def host_matches(hostname: str, allowed_host: str) -> bool:
    """Ana bilgisayar adı izin verilen alan adına ait mi."""
    hostname = (hostname or "").lower().rstrip(".")
    allowed_host = (allowed_host or "").lower().rstrip(".")
    if not hostname or not allowed_host:
        return False
    return hostname == allowed_host or hostname.endswith(f".{allowed_host}")


def resolves_to_public_address(hostname: str) -> bool:
    """Ana bilgisayar adının yalnızca genel IP'lere çözüldüğünü doğrula."""
    try:
        infos = socket.getaddrinfo(hostname, None)
    except socket.gaierror:
        return False

    addresses = {info[4][0] for info in infos}
    if not addresses:
        return False

    for address in addresses:
        try:
            ip = ipaddress.ip_address(address)
        except ValueError:
            return False
        if _is_blocked_ip(ip):
            return False
    return True


def check_url(url: str, allowed_hosts) -> str:
    """URL'yi şema, alan adı, port ve IP açısından doğrula.

    Uygun değilse BlockedRequestError yükseltir; uygunsa URL'yi döndürür.
    """
    parsed = urlparse(url)

    if parsed.scheme.lower() not in ALLOWED_SCHEMES:
        raise BlockedRequestError(f"İzin verilmeyen şema: {parsed.scheme}")

    hostname = parsed.hostname
    if not hostname:
        raise BlockedRequestError("Adreste ana bilgisayar adı yok")

    try:
        port = parsed.port
    except ValueError:
        # ":99999" ya da sayısal olmayan port
        raise BlockedRequestError("Geçersiz port") from None
    if port is not None and port not in ALLOWED_PORTS:
        raise BlockedRequestError(f"İzin verilmeyen port: {port}")

    if allowed_hosts and not any(
        host_matches(hostname, allowed) for allowed in allowed_hosts
    ):
        raise BlockedRequestError(f"İzin verilmeyen alan adı: {hostname}")

    # Doğrudan IP verilmişse veya ad yerel bir adrese çözülüyorsa reddet
    try:
        ip = ipaddress.ip_address(hostname)
    except ValueError:
        if not resolves_to_public_address(hostname):
            raise BlockedRequestError(
                f"Ana bilgisayar yerel bir adrese çözülüyor: {hostname}"
            )
    else:
        if _is_blocked_ip(ip):
            raise BlockedRequestError(f"İzin verilmeyen IP adresi: {hostname}")

    return url


def allowed_hosts_from_pattern(url_pattern: str) -> tuple:
    """Kaynak url_pattern değerinden izinli alan adını çıkar."""
    hostname = urlparse(url_pattern or "").hostname
    return (hostname,) if hostname else ()


def safe_get(session: requests.Session, url: str, allowed_hosts,
             timeout=(10, 30), verify_ssl: bool = True,
             max_bytes: int = MAX_RESPONSE_BYTES,
             cancel_check=None):
    """Doğrulanmış bir GET isteği yap.

    Yönlendirmeler elle izlenir ve her adım yeniden doğrulanır.
    Yanıt gövdesi akış halinde okunur, max_bytes sınırını aşarsa
    istek kesilir ve BlockedRequestError yükseltilir.

    cancel_check verilirse her yönlendirme adımında ve her gövde
    parçasında sorulur; True dönerse akış kesilir ve
    RequestCancelledError yükseltilir. Böylece uygulama kapanışı,
    yavaş bir aktarımın bitmesini beklemek zorunda kalmaz.

    Returns: (response, final_url)
    """
    current = check_url(url, allowed_hosts)

    for _ in range(MAX_REDIRECTS + 1):
        if cancel_check is not None and cancel_check():
            raise RequestCancelledError("İstek iptal edildi")

        response = session.get(
            current, timeout=timeout, verify=verify_ssl,
            allow_redirects=False, stream=True
        )

        if response.is_redirect or response.is_permanent_redirect:
            location = response.headers.get("Location")
            response.close()
            if not location:
                raise BlockedRequestError("Yönlendirme hedefi belirtilmemiş")
            current = check_url(
                requests.compat.urljoin(current, location), allowed_hosts
            )
            continue

        declared = response.headers.get("Content-Length")
        if declared and declared.isdigit() and int(declared) > max_bytes:
            response.close()
            raise BlockedRequestError(
                f"Yanıt çok büyük: {int(declared)} bayt"
            )

        chunks, total = [], 0
        try:
            for chunk in response.iter_content(chunk_size=64 * 1024):
                if cancel_check is not None and cancel_check():
                    raise RequestCancelledError("İstek iptal edildi")
                total += len(chunk)
                if total > max_bytes:
                    raise BlockedRequestError(
                        f"Yanıt boyut sınırını aştı: {max_bytes} bayt"
                    )
                chunks.append(chunk)
        finally:
            response.close()

        response._content = b"".join(chunks)
        return response, current

    raise BlockedRequestError("Çok fazla yönlendirme")
