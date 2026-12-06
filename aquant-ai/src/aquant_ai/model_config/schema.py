"""运行时模型连接契约与协议枚举定义（模型配置表已统一由 Java 主服务维护）。"""

from enum import StrEnum

from pydantic import BaseModel, ConfigDict


def _to_camel(value: str) -> str:
    head, *tail = value.split("_")
    return head + "".join(part.capitalize() for part in tail)


class ProviderType(StrEnum):
    """系统支持的供应商类型。"""

    OPENAI = "OPENAI"
    DEEPSEEK = "DEEPSEEK"
    QWEN = "QWEN"
    GEMINI = "GEMINI"
    MOONSHOT = "MOONSHOT"
    ZHIPU = "ZHIPU"
    OPENAI_COMPATIBLE = "OPENAI_COMPATIBLE"


class ApiMode(StrEnum):
    """模型调用使用的 OpenAI API 协议。"""

    RESPONSES = "RESPONSES"
    CHAT_COMPLETIONS = "CHAT_COMPLETIONS"


class RuntimeModelConfig(BaseModel):
    """从 Java 主服务内部接口读取的运行时模型连接配置。"""

    model_config = ConfigDict(
        alias_generator=_to_camel,
        populate_by_name=True,
        extra="ignore",
    )

    id: int
    provider_id: int
    provider_type: ProviderType
    base_url: str | None = None
    api_key_encrypted: str | None = None
    model_name: str
    api_mode: ApiMode
    supports_tool_calling: bool = False
    supports_structured_output: bool = False
    supports_streaming: bool = False
    supports_reasoning: bool = False
