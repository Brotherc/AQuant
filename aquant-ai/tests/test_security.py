import hashlib

import pytest

from aquant_ai.core.security import (
    CredentialCipher,
    build_internal_runtime_key,
    validate_public_https_url,
)


def test_credential_cipher_uses_v1_standard_base64_and_rejects_unversioned() -> None:
    cipher = CredentialCipher("AQuant@2026!ModelCredentialKey#1")

    encrypted = cipher.encrypt("sk-test-secret")

    assert encrypted.startswith("v1:")
    assert cipher.decrypt(encrypted) == "sk-test-secret"
    with pytest.raises(RuntimeError, match="版本不受支持"):
        cipher.decrypt("unversioned-ciphertext")


def test_build_internal_runtime_key_matches_java_sha256_derivation() -> None:
    master_key = "AQuant@2026!ModelCredentialKey#1"
    expected = hashlib.sha256(
        f"aquant-internal-runtime:{master_key}".encode()
    ).hexdigest()
    assert build_internal_runtime_key(master_key) == expected


@pytest.mark.parametrize(
    "url",
    [
        "http://api.example.com/v1",
        "https://localhost/v1",
        "https://127.0.0.1/v1",
        "https://10.0.0.8/v1",
        "https://user:password@api.example.com/v1",
    ],
)
def test_validate_public_https_url_rejects_unsafe_urls(url: str) -> None:
    with pytest.raises(ValueError):
        validate_public_https_url(url)


def test_validate_public_https_url_normalizes_trailing_slash() -> None:
    assert validate_public_https_url(" https://api.example.com/v1/ ") == (
        "https://api.example.com/v1"
    )
