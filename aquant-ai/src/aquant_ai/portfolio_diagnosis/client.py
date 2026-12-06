import asyncio

import httpx
from pydantic import BaseModel, ConfigDict, ValidationError

from aquant_ai.core.config import Settings
from aquant_ai.core.security import INTERNAL_KEY_HEADER, build_internal_runtime_key
from aquant_ai.model_config.schema import RuntimeModelConfig
from aquant_ai.portfolio_diagnosis.schema import BackendResponse, PortfolioDiagnosisContext


class RuntimeModelResponseEnvelope(BaseModel):
    """Java 主服务内部运行时模型接口响应信封。"""

    model_config = ConfigDict(extra="ignore")

    success: bool
    code: int
    message: str | None = None
    data: RuntimeModelConfig | None = None


class AQuantBackendError(RuntimeError):
    """Java 主服务调用失败或返回不符合约定时抛出的异常。"""

    def __init__(self, message: str, *, code: int | None = None):
        super().__init__(message)
        self.code = code


class AQuantBackendClient:
    """访问 AQuant Java 主服务，读取持仓会诊快照与运行时模型配置。"""

    def __init__(self, settings: Settings, client: httpx.AsyncClient | None = None):
        self._settings = settings
        self._owns_client = client is None
        self._client = client or httpx.AsyncClient(
            base_url=settings.aquant_backend_base_url.rstrip("/"),
            timeout=httpx.Timeout(
                connect=settings.aquant_backend_connect_timeout,
                read=settings.aquant_backend_read_timeout,
                write=settings.aquant_backend_read_timeout,
                pool=settings.aquant_backend_connect_timeout,
            ),
        )

    async def get_portfolio_diagnosis_context(
        self,
        portfolio_id: int,
        authorization: str,
    ) -> PortfolioDiagnosisContext:
        """转发用户 JWT，读取并严格校验指定组合的会诊快照。"""
        if not authorization.lower().startswith("bearer "):
            raise ValueError("authorization 必须是 Bearer Token")

        response = await self._get_with_retry(
            "/portfolio/diagnosis/context",
            params={"portfolioId": portfolio_id},
            headers={"Authorization": authorization},
        )
        try:
            payload = BackendResponse.model_validate(response.json())
        except (ValueError, ValidationError) as exc:
            raise AQuantBackendError("AQuant 主服务返回的会诊数据格式无效") from exc
        if not payload.success or payload.data is None:
            detail = payload.message or f"AQuant 主服务业务请求失败，code={payload.code}"
            raise AQuantBackendError(detail, code=payload.code)
        return payload.data

    async def get_runtime_model(
        self,
        authorization: str,
        model_id: int,
    ) -> RuntimeModelConfig:
        """转发用户 JWT 与内部鉴权摘要，获取用户指定的运行时模型配置。"""
        if not authorization.lower().startswith("bearer "):
            raise ValueError("authorization 必须是 Bearer Token")

        internal_key = build_internal_runtime_key(self._settings.model_credential_master_key)

        response = await self._get_with_retry(
            "/modelConfig/internal/runtime",
            params={"modelId": model_id},
            headers={
                "Authorization": authorization,
                INTERNAL_KEY_HEADER: internal_key,
            },
        )
        try:
            payload = RuntimeModelResponseEnvelope.model_validate(response.json())
        except (ValueError, ValidationError) as exc:
            raise AQuantBackendError("AQuant 主服务返回的模型配置格式无效") from exc
        if not payload.success or payload.data is None:
            detail = payload.message or f"AQuant 主服务模型查询失败，code={payload.code}"
            raise AQuantBackendError(detail, code=payload.code)
        return payload.data

    async def _get_with_retry(
        self,
        path: str,
        *,
        params: dict[str, int] | None = None,
        headers: dict[str, str],
    ) -> httpx.Response:
        response: httpx.Response | None = None
        retry_count = 0
        while True:
            try:
                response = await self._client.get(
                    path,
                    params=params,
                    headers=headers,
                )
                if response.status_code not in {502, 503, 504}:
                    break
            except (httpx.ConnectError, httpx.ConnectTimeout, httpx.ReadTimeout) as exc:
                if retry_count >= self._settings.aquant_backend_max_retries:
                    raise AQuantBackendError("AQuant 主服务暂时不可用") from exc
            if retry_count >= self._settings.aquant_backend_max_retries:
                break
            retry_count += 1
            await asyncio.sleep(0.1 * retry_count)

        if response is None:
            raise AQuantBackendError("AQuant 主服务未返回响应")
        try:
            response.raise_for_status()
        except httpx.HTTPStatusError as exc:
            raise AQuantBackendError(
                f"AQuant 主服务请求失败，HTTP {response.status_code}"
            ) from exc
        return response

    async def aclose(self) -> None:
        """仅关闭由当前实例创建的 HTTP 客户端。"""
        if self._owns_client:
            await self._client.aclose()

    async def __aenter__(self) -> "AQuantBackendClient":
        return self

    async def __aexit__(self, *_: object) -> None:
        await self.aclose()
