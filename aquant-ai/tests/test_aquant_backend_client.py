import asyncio
import base64

import httpx
import pytest
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

from aquant_ai.core.config import Settings
from aquant_ai.core.security import INTERNAL_KEY_HEADER, build_internal_runtime_key
from aquant_ai.model_config.provider_factory import ModelProviderFactory
from aquant_ai.model_config.schema import ApiMode, ProviderType
from aquant_ai.portfolio_diagnosis.client import AQuantBackendClient, AQuantBackendError


def diagnosis_response() -> dict:
    return {
        "success": True,
        "code": 0,
        "message": None,
        "data": {
            "schemaVersion": "1.0",
            "generatedAt": "2026-10-06T10:00:00",
            "dataAsOf": "2026-10-06",
            "tradeRangeStart": "2025-10-06",
            "tradeLimit": 500,
            "portfolio": {
                "id": 5,
                "name": "长期组合",
                "baseCurrency": "CNY",
                "benchmarkCode": None,
            },
            "overview": {
                "portfolioId": 5,
                "portfolioName": "长期组合",
                "baseCurrency": "CNY",
                "cashAmount": 1000,
                "marketValue": 0,
                "totalAsset": 1000,
                "costAmount": 0,
                "unrealizedProfit": 0,
                "unrealizedProfitRate": None,
                "positionCount": 0,
                "unpricedAssetCount": 0,
                "unsupportedCurrencyCount": 0,
                "calculateTime": "2026-10-06T10:00:00",
                "positions": [],
            },
            "accounts": [],
            "cashBalances": [],
            "positions": [],
            "assetSnapshots": [],
            "recentTrades": [],
            "dataQuality": {
                "latestQuoteDate": None,
                "missingPriceAssetCodes": [],
                "stalePriceAssetCodes": [],
                "unsupportedCurrencies": [],
                "warnings": ["当前组合没有持仓数据"],
            },
        },
    }


def test_client_forwards_authorization_and_validates_context() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        assert request.headers["Authorization"] == "Bearer user-token"
        assert request.url.params["portfolioId"] == "5"
        return httpx.Response(200, json=diagnosis_response())

    http_client = httpx.AsyncClient(
        base_url="http://backend.test",
        transport=httpx.MockTransport(handler),
    )
    client = AQuantBackendClient(Settings(aquant_backend_max_retries=0), http_client)

    result = asyncio.run(client.get_portfolio_diagnosis_context(5, "Bearer user-token"))

    assert result.portfolio.name == "长期组合"
    assert result.overview.total_asset == 1000
    assert result.data_quality.warnings == ["当前组合没有持仓数据"]
    asyncio.run(http_client.aclose())


def test_client_rejects_invalid_backend_contract() -> None:
    http_client = httpx.AsyncClient(
        base_url="http://backend.test",
        transport=httpx.MockTransport(
            lambda _: httpx.Response(200, json={"success": True, "code": 0, "data": {}})
        ),
    )
    client = AQuantBackendClient(Settings(aquant_backend_max_retries=0), http_client)

    with pytest.raises(AQuantBackendError, match="数据格式无效"):
        asyncio.run(client.get_portfolio_diagnosis_context(5, "Bearer user-token"))
    asyncio.run(http_client.aclose())


def test_client_retries_a_temporary_backend_failure() -> None:
    request_count = 0

    def handler(_: httpx.Request) -> httpx.Response:
        nonlocal request_count
        request_count += 1
        if request_count == 1:
            return httpx.Response(503)
        return httpx.Response(200, json=diagnosis_response())

    http_client = httpx.AsyncClient(
        base_url="http://backend.test",
        transport=httpx.MockTransport(handler),
    )
    client = AQuantBackendClient(Settings(aquant_backend_max_retries=1), http_client)

    result = asyncio.run(client.get_portfolio_diagnosis_context(5, "Bearer user-token"))

    assert result.portfolio.id == 5
    assert request_count == 2
    asyncio.run(http_client.aclose())


def test_client_fetches_runtime_model_and_factory_builds_run_config() -> None:
    master_key = "AQuant@2026!ModelCredentialKey#1"
    nonce = b"\x01" * 12
    encrypted_bytes = AESGCM(master_key.encode("utf-8")).encrypt(
        nonce, b"sk-runtime-key", None
    )
    java_cipher_text = "v1:" + base64.b64encode(nonce + encrypted_bytes).decode("ascii")
    expected_internal_key = build_internal_runtime_key(master_key)

    def handler(request: httpx.Request) -> httpx.Response:
        assert request.url.path == "/modelConfig/internal/runtime"
        assert request.url.params["modelId"] == "12"
        assert request.headers["Authorization"] == "Bearer user-token"
        assert request.headers[INTERNAL_KEY_HEADER] == expected_internal_key
        return httpx.Response(
            200,
            json={
                "success": True,
                "code": 0,
                "message": None,
                "data": {
                    "id": 12,
                    "providerId": 3,
                    "providerType": "DEEPSEEK",
                    "baseUrl": "https://api.deepseek.com",
                    "apiKeyEncrypted": java_cipher_text,
                    "modelName": "deepseek-chat",
                    "apiMode": "CHAT_COMPLETIONS",
                    "supportsToolCalling": True,
                    "supportsStructuredOutput": False,
                    "supportsStreaming": True,
                    "supportsReasoning": False,
                },
            },
        )

    settings = Settings(
        aquant_backend_max_retries=0,
        model_credential_master_key=master_key,
    )
    http_client = httpx.AsyncClient(
        base_url="http://backend.test",
        transport=httpx.MockTransport(handler),
    )
    client = AQuantBackendClient(settings, http_client)
    factory = ModelProviderFactory(client, settings)

    runtime_model = asyncio.run(factory.create("Bearer user-token", model_id=12))

    assert runtime_model.model_id == 12
    assert runtime_model.model_name == "deepseek-chat"
    assert runtime_model.config.provider_type == ProviderType.DEEPSEEK
    assert runtime_model.config.api_mode == ApiMode.CHAT_COMPLETIONS
    assert runtime_model.run_config.tracing_disabled is True
    asyncio.run(http_client.aclose())
