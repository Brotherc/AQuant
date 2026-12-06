import asyncio

import pytest
from fastapi import HTTPException
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine

from aquant_ai.core.database import Base
from aquant_ai.model_config.schema import ApiMode, ProviderType, RuntimeModelConfig
from aquant_ai.portfolio_diagnosis.client import AQuantBackendError
from aquant_ai.portfolio_diagnosis.router import router as portfolio_diagnosis_router
from aquant_ai.portfolio_diagnosis.service import PortfolioDiagnosisService
from aquant_ai.portfolio_diagnosis.task_schema import (
    DiagnosisStartRequest,
    DiagnosisStatus,
)


class StubRuntimeModelClient:
    """模拟 Java 主服务内部运行时模型查询接口。"""

    def __init__(self, models_by_token: dict[str, list[RuntimeModelConfig]]):
        self._models_by_token = models_by_token

    async def get_runtime_model(
        self,
        authorization: str,
        model_id: int,
    ) -> RuntimeModelConfig:
        models = self._models_by_token.get(authorization, [])
        for item in models:
            if item.id == model_id:
                return item
        raise AQuantBackendError("模型配置不存在", code=1000503)


def make_runtime_model(model_id: int) -> RuntimeModelConfig:
    return RuntimeModelConfig(
        id=model_id,
        provider_id=1,
        provider_type=ProviderType.OPENAI,
        base_url="https://api.openai.com/v1",
        api_key_encrypted=None,
        model_name=f"model-{model_id}",
        api_mode=ApiMode.RESPONSES,
        supports_tool_calling=True,
        supports_structured_output=True,
        supports_streaming=True,
        supports_reasoning=False,
    )


async def create_session() -> tuple[AsyncSession, object]:
    engine = create_async_engine("sqlite+aiosqlite:///:memory:")
    async with engine.begin() as connection:
        await connection.run_sync(Base.metadata.create_all)
    session_factory = async_sessionmaker(engine, expire_on_commit=False)
    return session_factory(), engine


def test_start_is_idempotent_and_isolated_by_user() -> None:
    async def run() -> None:
        session, engine = await create_session()
        client = StubRuntimeModelClient({"Bearer user-7": [make_runtime_model(101)]})
        async with session:
            service = PortfolioDiagnosisService(session, client)
            request = DiagnosisStartRequest(portfolio_id=10, model_id=101, request_id="request-1")

            first = await service.start(7, request, "Bearer user-7")
            second = await service.start(7, request, "Bearer user-7")

            assert first.id == second.id
            assert first.model_id == 101
            assert first.status == DiagnosisStatus.PENDING
            assert len(await service.list(7, 10)) == 1
            assert await service.list(8, 10) == []
            with pytest.raises(HTTPException) as exc_info:
                await service.detail(8, first.id)
            assert exc_info.value.status_code == 404
        await engine.dispose()

    asyncio.run(run())


def test_status_machine_rejects_skipped_steps_and_allows_success_path() -> None:
    async def run() -> None:
        session, engine = await create_session()
        client = StubRuntimeModelClient({"Bearer user-7": [make_runtime_model(101)]})
        async with session:
            service = PortfolioDiagnosisService(session, client)
            diagnosis = await service.start(
                7, DiagnosisStartRequest(portfolio_id=10, model_id=101), "Bearer user-7"
            )

            with pytest.raises(HTTPException) as exc_info:
                await service.transition_status(7, diagnosis.id, DiagnosisStatus.SUCCESS)
            assert exc_info.value.status_code == 409

            collecting = await service.transition_status(
                7, diagnosis.id, DiagnosisStatus.COLLECTING
            )
            analyzing = await service.transition_status(
                7, diagnosis.id, DiagnosisStatus.ANALYZING
            )
            synthesizing = await service.transition_status(
                7, diagnosis.id, DiagnosisStatus.SYNTHESIZING
            )
            succeeded = await service.transition_status(
                7, diagnosis.id, DiagnosisStatus.SUCCESS
            )

            assert collecting.started_at is not None
            assert analyzing.status == DiagnosisStatus.ANALYZING
            assert synthesizing.status == DiagnosisStatus.SYNTHESIZING
            assert succeeded.status == DiagnosisStatus.SUCCESS
            assert succeeded.completed_at is not None
        await engine.dispose()

    asyncio.run(run())


def test_failed_task_can_retry_and_pending_task_can_cancel() -> None:
    async def run() -> None:
        session, engine = await create_session()
        client = StubRuntimeModelClient({"Bearer user-7": [make_runtime_model(101)]})
        async with session:
            service = PortfolioDiagnosisService(session, client)
            failed_task = await service.start(
                7, DiagnosisStartRequest(portfolio_id=10, model_id=101), "Bearer user-7"
            )
            await service.transition_status(
                7, failed_task.id, DiagnosisStatus.COLLECTING
            )
            failed = await service.transition_status(
                7,
                failed_task.id,
                DiagnosisStatus.FAILED,
                error_message="模拟失败",
            )
            retried = await service.retry(7, failed.id)

            assert failed.error_message == "模拟失败"
            assert retried.status == DiagnosisStatus.PENDING
            assert retried.error_message is None
            assert retried.started_at is None
            assert retried.completed_at is None

            cancellable = await service.start(
                7, DiagnosisStartRequest(portfolio_id=11, model_id=101), "Bearer user-7"
            )
            cancelled = await service.cancel(7, cancellable.id)
            assert cancelled.status == DiagnosisStatus.CANCELLED
            with pytest.raises(HTTPException) as exc_info:
                await service.cancel(7, cancellable.id)
            assert exc_info.value.status_code == 409
        await engine.dispose()

    asyncio.run(run())


def test_explicit_model_must_belong_to_current_user() -> None:
    async def run() -> None:
        session, engine = await create_session()
        client = StubRuntimeModelClient(
            {
                "Bearer user-7": [make_runtime_model(101)],
                "Bearer user-8": [make_runtime_model(202)],
            }
        )
        async with session:
            service = PortfolioDiagnosisService(session, client)

            with pytest.raises(HTTPException) as exc_info:
                await service.start(
                    7,
                    DiagnosisStartRequest(
                        portfolio_id=10,
                        model_id=202,
                    ),
                    "Bearer user-7",
                )
            assert exc_info.value.status_code == 422
        await engine.dispose()

    asyncio.run(run())


def test_portfolio_diagnosis_routes_follow_api_conventions() -> None:
    """会诊接口仅使用 GET/POST，且不使用路径参数。"""
    assert portfolio_diagnosis_router.routes
    for route in portfolio_diagnosis_router.routes:
        assert "{" not in route.path
        assert route.methods <= {"GET", "POST"}
