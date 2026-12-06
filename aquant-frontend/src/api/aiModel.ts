import request from '@/utils/request';
import type { ResponseDTO } from './stock';

export type ProviderType =
  | 'OPENAI'
  | 'DEEPSEEK'
  | 'QWEN'
  | 'GEMINI'
  | 'MOONSHOT'
  | 'ZHIPU'
  | 'OPENAI_COMPATIBLE';
export type ApiMode = 'RESPONSES' | 'CHAT_COMPLETIONS';

/** 模型供应商连接，API Key 只暴露是否存在及末四位提示。 */
export interface ModelProvider {
  id: number;
  name: string;
  provider_type: ProviderType;
  builtin: boolean;
  base_url?: string;
  has_api_key: boolean;
  api_key_hint?: string;
  model_count: number;
  created_at: string;
  updated_at: string;
}

/** 创建或更新供应商时提交的数据。 */
export interface ModelProviderPayload {
  name?: string;
  provider_type?: ProviderType;
  base_url?: string;
  api_key?: string;
}

/** 可供 Agent Workflow 使用的模型及能力声明。 */
export interface AiModelConfig {
  id: number;
  provider_id: number;
  provider_name: string;
  provider_type: ProviderType;
  model_name: string;
  api_mode: ApiMode;
  supports_tool_calling: boolean;
  supports_structured_output: boolean;
  supports_streaming: boolean;
  supports_reasoning: boolean;
  extra_settings: Record<string, unknown>;
  last_test_status?: 'SUCCESS' | 'FAILED';
  last_test_message?: string;
  last_test_at?: string;
  created_at: string;
  updated_at: string;
}

/** 创建或更新模型时提交的数据。 */
export interface AiModelPayload {
  provider_id: number;
  model_name: string;
}

/** 最小文本请求的连接测试结果。 */
export interface ModelTestResult {
  success: boolean;
  message: string;
  latency_ms: number;
}

interface ProviderRespDTO {
  id: number;
  name: string;
  providerType: ProviderType;
  builtin?: boolean;
  baseUrl?: string;
  hasApiKey: boolean;
  apiKeyHint?: string;
  modelCount: number;
  createdAt: string;
  updatedAt: string;
}

interface ModelRespDTO {
  id: number;
  providerId: number;
  providerName: string;
  providerType: ProviderType;
  modelName: string;
  apiMode: ApiMode;
  supportsToolCalling: boolean;
  supportsStructuredOutput: boolean;
  supportsStreaming: boolean;
  supportsReasoning: boolean;
  extraSettings?: Record<string, unknown>;
  lastTestStatus?: 'SUCCESS' | 'FAILED';
  lastTestMessage?: string;
  lastTestAt?: string;
  createdAt: string;
  updatedAt: string;
}

interface ModelTestRespDTO {
  success: boolean;
  message: string;
  latencyMs: number;
}

const unwrapResponse = <T>(res: { data: ResponseDTO<T> }): T => {
  if (!res.data?.success) {
    throw new Error(res.data?.message || '模型管理请求失败');
  }
  return res.data.data;
};

const toProviderReq = (data: Partial<ModelProviderPayload>) => {
  const req: Record<string, unknown> = {};
  if (data.name !== undefined) req.name = data.name;
  if (data.provider_type !== undefined) req.providerType = data.provider_type;
  if (data.base_url !== undefined) req.baseUrl = data.base_url;
  if (data.api_key !== undefined) req.apiKey = data.api_key;
  return req;
};

const fromProviderResp = (dto: ProviderRespDTO): ModelProvider => ({
  id: dto.id,
  name: dto.name,
  provider_type: dto.providerType,
  builtin: dto.builtin ?? dto.providerType !== 'OPENAI_COMPATIBLE',
  base_url: dto.baseUrl ?? undefined,
  has_api_key: dto.hasApiKey,
  api_key_hint: dto.apiKeyHint ?? undefined,
  model_count: dto.modelCount ?? 0,
  created_at: dto.createdAt,
  updated_at: dto.updatedAt
});

const toModelReq = (data: Partial<AiModelPayload>) => {
  const req: Record<string, unknown> = {};
  if (data.provider_id !== undefined) req.providerId = data.provider_id;
  if (data.model_name !== undefined) req.modelName = data.model_name;
  return req;
};

const fromModelResp = (dto: ModelRespDTO): AiModelConfig => ({
  id: dto.id,
  provider_id: dto.providerId,
  provider_name: dto.providerName,
  provider_type: dto.providerType,
  model_name: dto.modelName,
  api_mode: dto.apiMode,
  supports_tool_calling: dto.supportsToolCalling,
  supports_structured_output: dto.supportsStructuredOutput,
  supports_streaming: dto.supportsStreaming,
  supports_reasoning: dto.supportsReasoning,
  extra_settings: dto.extraSettings ?? {},
  last_test_status: dto.lastTestStatus ?? undefined,
  last_test_message: dto.lastTestMessage ?? undefined,
  last_test_at: dto.lastTestAt ?? undefined,
  created_at: dto.createdAt,
  updated_at: dto.updatedAt
});

export const getModelProviders = async (builtin?: boolean): Promise<ModelProvider[]> => {
  const res = await request.get<ResponseDTO<ProviderRespDTO[]>>('/modelConfig/provider/list', {
    params: builtin === undefined ? undefined : { builtin }
  });
  return (unwrapResponse(res) || []).map(fromProviderResp);
};

export const createModelProvider = async (data: ModelProviderPayload): Promise<ModelProvider> => {
  const res = await request.post<ResponseDTO<ProviderRespDTO>>(
    '/modelConfig/provider/create',
    toProviderReq(data)
  );
  return fromProviderResp(unwrapResponse(res));
};

export const updateModelProvider = async (
  id: number,
  data: Partial<ModelProviderPayload>
): Promise<ModelProvider> => {
  const res = await request.post<ResponseDTO<ProviderRespDTO>>(
    '/modelConfig/provider/update',
    { id, ...toProviderReq(data) }
  );
  return fromProviderResp(unwrapResponse(res));
};

export const deleteModelProvider = async (id: number): Promise<void> => {
  const res = await request.post<ResponseDTO<void>>('/modelConfig/provider/delete', { id });
  unwrapResponse(res);
};

export const getAiModels = async (providerId?: number): Promise<AiModelConfig[]> => {
  const res = await request.get<ResponseDTO<ModelRespDTO[]>>('/modelConfig/model/list', {
    params: providerId === undefined ? undefined : { providerId }
  });
  return (unwrapResponse(res) || []).map(fromModelResp);
};

/** 同步并持久化指定供应商下的可用对话模型。 */
export const syncAiModels = async (providerId: number): Promise<AiModelConfig[]> => {
  const res = await request.post<ResponseDTO<ModelRespDTO[]>>(
    '/modelConfig/model/sync',
    { id: providerId },
    { timeout: 30000 }
  );
  return (unwrapResponse(res) || []).map(fromModelResp);
};

export const createAiModel = async (data: AiModelPayload): Promise<AiModelConfig> => {
  const res = await request.post<ResponseDTO<ModelRespDTO>>(
    '/modelConfig/model/create',
    toModelReq(data)
  );
  return fromModelResp(unwrapResponse(res));
};

export const updateAiModel = async (
  id: number,
  data: { model_name: string }
): Promise<AiModelConfig> => {
  const res = await request.post<ResponseDTO<ModelRespDTO>>(
    '/modelConfig/model/update',
    { id, modelName: data.model_name }
  );
  return fromModelResp(unwrapResponse(res));
};

export const deleteAiModel = async (id: number): Promise<void> => {
  const res = await request.post<ResponseDTO<void>>('/modelConfig/model/delete', { id });
  unwrapResponse(res);
};

export const testAiModel = async (id: number): Promise<ModelTestResult> => {
  const res = await request.post<ResponseDTO<ModelTestRespDTO>>('/modelConfig/model/test', { id });
  const dto = unwrapResponse(res);
  return {
    success: dto.success,
    message: dto.message,
    latency_ms: dto.latencyMs
  };
};
