from dataclasses import dataclass
from typing import Protocol

from agents import RunConfig
from agents.models.openai_provider import OpenAIProvider

from aquant_ai.core.config import Settings
from aquant_ai.core.security import CredentialCipher
from aquant_ai.model_config.schema import ApiMode, RuntimeModelConfig


class RuntimeModelClientProtocol(Protocol):
    """获取运行时模型配置的客户端契约。"""

    async def get_runtime_model(
        self,
        authorization: str,
        model_id: int,
    ) -> RuntimeModelConfig: ...


@dataclass(frozen=True)
class RuntimeModel:
    """Agent 执行一次任务所需的模型标识、能力声明和运行配置。"""

    model_id: int
    model_name: str
    config: RuntimeModelConfig
    run_config: RunConfig


class ModelProviderFactory:
    """把从 Java 主服务获取的运行时模型配置转换为 OpenAI Agents SDK 运行配置。"""

    def __init__(self, backend_client: RuntimeModelClientProtocol, settings: Settings):
        self.backend_client = backend_client
        self.settings = settings

    async def create(
        self,
        authorization: str,
        model_id: int,
    ) -> RuntimeModel:
        """按指定模型构造隔离的 Agent 运行环境。"""
        runtime_config = await self.backend_client.get_runtime_model(authorization, model_id)
        api_key: str | None = None
        if runtime_config.api_key_encrypted:
            api_key = CredentialCipher(self.settings.model_credential_master_key).decrypt(
                runtime_config.api_key_encrypted
            )
        provider = OpenAIProvider(
            api_key=api_key or "not-required",
            base_url=runtime_config.base_url,
            use_responses=runtime_config.api_mode == ApiMode.RESPONSES,
        )
        return RuntimeModel(
            model_id=runtime_config.id,
            model_name=runtime_config.model_name,
            config=runtime_config,
            run_config=RunConfig(
                model=runtime_config.model_name,
                model_provider=provider,
                tracing_disabled=not self.settings.agent_tracing_enabled,
                # 即使启用 tracing，也不上传提示词、工具参数等敏感业务数据。
                trace_include_sensitive_data=False,
                workflow_name="AQuant portfolio workflow",
            ),
        )
