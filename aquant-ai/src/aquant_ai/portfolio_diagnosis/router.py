from collections.abc import AsyncIterator
from typing import Annotated

from fastapi import APIRouter, Depends, Query, status
from sqlalchemy.ext.asyncio import AsyncSession

from aquant_ai.core.config import Settings, get_settings
from aquant_ai.core.database import get_db_session
from aquant_ai.core.security import CurrentUser, get_bearer_authorization, get_current_user
from aquant_ai.portfolio_diagnosis.client import AQuantBackendClient
from aquant_ai.portfolio_diagnosis.service import PortfolioDiagnosisService
from aquant_ai.portfolio_diagnosis.task_schema import (
    DiagnosisActionRequest,
    DiagnosisDetailResponse,
    DiagnosisListItemResponse,
    DiagnosisStartRequest,
)

router = APIRouter(prefix="/portfolioDiagnosis", tags=["portfolioDiagnosis"])

SessionDep = Annotated[AsyncSession, Depends(get_db_session)]
SettingsDep = Annotated[Settings, Depends(get_settings)]
CurrentUserDep = Annotated[CurrentUser, Depends(get_current_user)]
BearerAuthDep = Annotated[str, Depends(get_bearer_authorization)]
DiagnosisIdQuery = Annotated[int, Query(alias="diagnosisId")]
PortfolioIdQuery = Annotated[int, Query(alias="portfolioId")]


async def get_backend_client(
    settings: SettingsDep,
) -> AsyncIterator[AQuantBackendClient]:
    """按请求创建并自动关闭 Java 主服务客户端。"""
    async with AQuantBackendClient(settings) as client:
        yield client


BackendClientDep = Annotated[AQuantBackendClient, Depends(get_backend_client)]


def get_service(
    session: SessionDep,
    backend_client: BackendClientDep,
) -> PortfolioDiagnosisService:
    """按请求创建会诊服务实例。"""
    return PortfolioDiagnosisService(session, backend_client)


ServiceDep = Annotated[PortfolioDiagnosisService, Depends(get_service)]


@router.post(
    "/start",
    response_model=DiagnosisDetailResponse,
    status_code=status.HTTP_201_CREATED,
)
async def start_diagnosis(
    payload: DiagnosisStartRequest,
    user: CurrentUserDep,
    authorization: BearerAuthDep,
    service: ServiceDep,
) -> DiagnosisDetailResponse:
    return await service.start(user.user_id, payload, authorization)


@router.get("/detail", response_model=DiagnosisDetailResponse)
async def get_diagnosis_detail(
    diagnosis_id: DiagnosisIdQuery,
    user: CurrentUserDep,
    service: ServiceDep,
) -> DiagnosisDetailResponse:
    return await service.detail(user.user_id, diagnosis_id)


@router.get("/list", response_model=list[DiagnosisListItemResponse])
async def list_diagnoses(
    portfolio_id: PortfolioIdQuery,
    user: CurrentUserDep,
    service: ServiceDep,
) -> list[DiagnosisListItemResponse]:
    return await service.list(user.user_id, portfolio_id)


@router.post("/retry", response_model=DiagnosisDetailResponse)
async def retry_diagnosis(
    payload: DiagnosisActionRequest,
    user: CurrentUserDep,
    service: ServiceDep,
) -> DiagnosisDetailResponse:
    return await service.retry(user.user_id, payload.diagnosis_id)


@router.post("/cancel", response_model=DiagnosisDetailResponse)
async def cancel_diagnosis(
    payload: DiagnosisActionRequest,
    user: CurrentUserDep,
    service: ServiceDep,
) -> DiagnosisDetailResponse:
    return await service.cancel(user.user_id, payload.diagnosis_id)
