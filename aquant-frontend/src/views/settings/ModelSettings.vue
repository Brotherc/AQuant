<template>
  <div class="model-settings-page" :class="{ 'is-embedded': props.embedded }">
    <section v-if="!props.embedded" class="settings-hero">
      <div class="hero-left">
        <div class="settings-eyebrow">AI WORKSPACE</div>
        <h1>模型与供应商配置</h1>
        <p>统一管理各大 LLM 供应商的 API 接入点、密钥与模型能力矩阵，为量化投研与 AI 诊断提供智能动力。</p>
      </div>
      <div class="security-note">
        <safety-certificate-outlined class="security-icon" />
        <div class="security-text">
          <strong>密钥本地加密存储</strong>
          <span>安全隔离保护，页面绝不回显完整 API 密钥</span>
        </div>
      </div>
    </section>

    <section class="settings-workspace">
      <a-spin :spinning="loading">
        <div class="workspace-layout">
          <!-- 左侧供应商列表 -->
          <aside class="provider-panel">
            <div class="panel-heading">
              <div class="provider-tabs" role="tablist" aria-label="供应商分类">
                <button
                  type="button"
                  role="tab"
                  class="provider-tab-btn"
                  :class="{ 'is-active': providerTab === 'builtin' }"
                  :aria-selected="providerTab === 'builtin'"
                  @click="switchProviderTab('builtin')"
                >
                  默认
                </button>
                <button
                  type="button"
                  role="tab"
                  class="provider-tab-btn"
                  :class="{ 'is-active': providerTab === 'custom' }"
                  :aria-selected="providerTab === 'custom'"
                  @click="switchProviderTab('custom')"
                >
                  自定义
                </button>
              </div>
              <a-button
                v-if="providerTab === 'custom'"
                type="primary"
                size="small"
                class="add-provider-btn"
                @click="openCustomProviderModal()"
              >
                <plus-outlined />
                <span>新增</span>
              </a-button>
            </div>

            <div v-if="displayedProviders.length" class="provider-list" @scroll="closeProviderOverlays">
              <article
                v-for="provider in displayedProviders"
                :key="provider.id"
                class="provider-item"
                :class="{ 'is-active': provider.id === selectedProviderId }"
                @click="selectProvider(provider.id)"
              >
                <div class="provider-card-inner">
                  <!-- 顶部信息：图标、名称与操作。 -->
                  <div class="provider-header">
                    <div class="provider-brand">
                      <div class="brand-avatar">
                        <provider-logo :type="provider.provider_type" :size="20" />
                      </div>
                      <div class="brand-info">
                        <div class="brand-name" :title="provider.name">{{ provider.name }}</div>
                      </div>
                    </div>

                    <div class="provider-header-right">
                      <span v-if="provider.model_count > 0" class="provider-model-count">
                        {{ provider.model_count }}
                      </span>
                      <div class="provider-actions" @click.stop>
                        <a-dropdown
                          :trigger="['click']"
                          :open="openedProviderMenuId === provider.id"
                          placement="bottomRight"
                          @open-change="handleProviderMenuOpenChange(provider.id, $event)"
                        >
                          <button type="button" class="more-btn" aria-label="更多操作">
                            <more-outlined />
                          </button>
                          <template #overlay>
                            <a-menu class="custom-dropdown-menu">
                              <a-menu-item
                                v-if="provider.builtin"
                                @click="openApiKeyModal(provider)"
                              >
                                {{ provider.has_api_key ? '修改密钥' : '配置密钥' }}
                              </a-menu-item>
                              <template v-else>
                                <a-menu-item @click="openCustomProviderModal(provider)">
                                  编辑
                                </a-menu-item>
                                <a-menu-divider />
                                <a-menu-item danger @click.stop>
                                  <div class="provider-delete-menu-item" @click.stop>
                                    <a-popconfirm
                                      :title="provider.model_count
                                        ? `确定删除该供应商及其下的 ${provider.model_count} 个模型？`
                                        : '确定删除该供应商？'"
                                      ok-text="确认删除"
                                      cancel-text="取消"
                                      :open="deleteConfirmProviderId === provider.id"
                                      placement="rightTop"
                                      @open-change="handleProviderDeleteConfirmOpenChange(provider.id, $event)"
                                      @confirm="removeProvider(provider)"
                                    >
                                      <div class="provider-delete-trigger">删除</div>
                                    </a-popconfirm>
                                  </div>
                                </a-menu-item>
                              </template>
                            </a-menu>
                          </template>
                        </a-dropdown>
                      </div>
                    </div>
                  </div>
                </div>
              </article>
            </div>

            <div v-else class="provider-empty">
              <a-empty
                :description="providerTab === 'custom' ? '暂无自定义供应商' : '暂无默认供应商'"
                :image="simpleImage"
              />
            </div>
          </aside>

          <!-- 右侧模型矩阵列表 -->
          <main class="model-panel" :class="{ 'is-welcome': !selectedProvider }">
            <!-- 顶部操作栏 -->
            <div v-if="selectedProvider" class="model-toolbar">
              <div class="provider-connection-summary">
                <div class="connection-meta connection-meta-url">
                  <span class="connection-label">API 地址</span>
                  <code class="connection-value connection-url">
                    {{ selectedProvider.base_url || '未配置' }}
                  </code>
                </div>
                <span class="connection-divider" aria-hidden="true"></span>
                <div class="connection-meta">
                  <span class="connection-label">API 密钥</span>
                  <span
                    class="connection-status-dot"
                    :class="{ 'is-configured': selectedProvider.has_api_key }"
                    aria-hidden="true"
                  ></span>
                  <code class="connection-value connection-key">
                    {{ selectedProvider.has_api_key ? (selectedProvider.api_key_hint || '已配置') : '未配置' }}
                  </code>
                </div>
              </div>
              <a-tooltip :title="selectedProvider.has_api_key ? '' : '请先配置当前供应商的 API 密钥'">
                <span class="add-model-btn-wrap">
                  <a-dropdown
                    :trigger="['click']"
                    placement="bottomRight"
                    :disabled="!selectedProvider.has_api_key || syncingModels"
                  >
                    <a-button
                      type="primary"
                      class="add-model-btn"
                      :loading="syncingModels"
                      :disabled="!selectedProvider.has_api_key"
                    >
                      <span>{{ syncingModels ? '同步中...' : '添加模型' }}</span>
                      <down-outlined v-if="!syncingModels" class="add-model-dropdown-arrow" />
                    </a-button>
                    <template #overlay>
                      <a-menu>
                        <a-menu-item
                          v-if="!selectedProvider.builtin"
                          key="manual"
                          @click="openModelModal()"
                        >
                          手动添加
                        </a-menu-item>
                        <a-menu-item key="sync" @click="handleSyncModels(selectedProvider)">
                          同步模型
                        </a-menu-item>
                      </a-menu>
                    </template>
                  </a-dropdown>
                </span>
              </a-tooltip>
            </div>

            <!-- 空状态：未选择供应商 -->
            <div v-else class="model-empty-welcome">
              <a-empty
                :description="providerTab === 'custom' ? '请在左侧点击「新增」添加自定义供应商' : '请在左侧选择供应商'"
                :image="simpleImage"
              />
            </div>

            <!-- 模型数据表格 -->
            <div v-if="selectedProvider" class="model-table-container">
              <a-table
                :columns="modelColumns"
                :data-source="models"
                :pagination="false"
                :scroll="{ y: 460 }"
                row-key="id"
                class="modern-model-table"
              >
                <template #bodyCell="{ column, record }">
                  <!-- 模型标识 -->
                  <template v-if="column.key === 'modelName'">
                    <span class="model-code-tag">{{ record.model_name }}</span>
                  </template>

                  <!-- 连通性测试状态 -->
                  <template v-else-if="column.key === 'testStatus'">
                    <span class="model-table-text">{{ statusLabel(record.last_test_status) }}</span>
                  </template>

                  <!-- 操作列 -->
                  <template v-else-if="column.key === 'action'">
                    <div class="table-action-btns">
                       <a-button
                        type="link"
                        size="small"
                        class="action-btn action-test"
                        :loading="testingModelId === record.id"
                        @click="handleTest(record)"
                      >
                        <span>测试</span>
                      </a-button>

                      <template v-if="!selectedProvider?.builtin">
                        <a-button
                          type="link"
                          size="small"
                          class="action-btn action-edit"
                          @click="openModelModal(record)"
                        >
                          <span>编辑</span>
                        </a-button>

                        <a-popconfirm
                          title="确定删除此模型配置？"
                          ok-text="确认删除"
                          cancel-text="取消"
                          placement="topRight"
                          @confirm="removeModel(record)"
                        >
                          <a-button type="link" size="small" class="action-btn action-delete">
                            <span>删除</span>
                          </a-button>
                        </a-popconfirm>
                      </template>
                    </div>
                  </template>
                </template>

                <template #emptyText>
                  <div class="table-empty-box">
                    <a-empty
                      :description="!selectedProvider.has_api_key
                        ? '请先配置当前供应商的 API 密钥'
                        : (selectedProvider.builtin ? '点击右上角「添加模型」同步可用模型' : '点击右上角「添加模型」手动添加或同步可用模型')"
                      :image="simpleImage"
                    />
                  </div>
                </template>
              </a-table>
            </div>
          </main>
        </div>
      </a-spin>
    </section>

    <!-- 弹窗 1：配置/修改密钥 或 新增/编辑自定义供应商 -->
    <a-modal
      v-model:open="providerModalOpen"
      :title="providerModalTitle"
      :confirm-loading="providerSaving"
      :width="isKeyOnlyModal ? '420px' : '500px'"
      ok-text="保存"
      cancel-text="取消"
      centered
      class="custom-form-modal"
      @ok="saveProvider"
    >
      <a-form ref="providerFormRef" :model="providerForm" :rules="providerRules" layout="vertical" class="modern-form">
        <template v-if="!isKeyOnlyModal">
          <a-form-item label="名称" name="name">
            <a-input v-model:value="providerForm.name" placeholder="例如: 硅基流动 / OpenRouter" />
          </a-form-item>

          <a-form-item label="API 地址" name="base_url">
            <a-input
              v-model:value="providerForm.base_url"
              placeholder="例如: https://api.siliconflow.cn/v1"
            />
          </a-form-item>
        </template>

        <a-form-item
          :label="isKeyOnlyModal ? undefined : 'API 密钥'"
          name="api_key"
          :class="{ 'key-only-form-item': isKeyOnlyModal }"
        >
          <a-input-password
            v-model:value="providerForm.api_key"
            :placeholder="apiKeyPlaceholder"
            autocomplete="new-password"
          />
          <div v-if="!isKeyOnlyModal && editingProvider?.api_key_hint" class="form-hint-info">
            当前生效密钥掩码：<code>{{ editingProvider.api_key_hint }}</code>
          </div>
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 弹窗 2：模型编辑/新增 -->
    <a-modal
      v-model:open="modelModalOpen"
      :title="editingModel ? '编辑模型' : '添加模型'"
      :confirm-loading="modelSaving"
      width="440px"
      ok-text="保存"
      cancel-text="取消"
      centered
      class="custom-form-modal"
      @ok="saveModel"
    >
      <a-form ref="modelFormRef" :model="modelForm" :rules="modelRules" layout="vertical" class="modern-form">
        <a-form-item label="模型标识" name="model_name">
          <a-input
            v-model:value="modelForm.model_name"
            placeholder="例如: deepseek-chat / Qwen/Qwen2.5-72B"
          />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue';
import { message, Empty, type FormInstance, type TableColumnsType } from 'ant-design-vue';
import {
  DownOutlined,
  MoreOutlined,
  PlusOutlined,
  SafetyCertificateOutlined
} from '@ant-design/icons-vue';
import ProviderLogo from '@/components/ProviderLogo.vue';
import {
  createAiModel,
  createModelProvider,
  deleteAiModel,
  deleteModelProvider,
  getAiModels,
  getModelProviders,
  syncAiModels,
  testAiModel,
  updateAiModel,
  updateModelProvider,
  type AiModelConfig,
  type AiModelPayload,
  type ModelProvider,
  type ModelProviderPayload
} from '@/api/aiModel';

const simpleImage = Empty.PRESENTED_IMAGE_SIMPLE;

const props = withDefaults(defineProps<{
  embedded?: boolean;
}>(), {
  embedded: false
});

type ProviderTab = 'builtin' | 'custom';

const loading = ref(false);
const providers = ref<ModelProvider[]>([]);
const models = ref<AiModelConfig[]>([]);
const providerTab = ref<ProviderTab>('builtin');
const selectedProviderId = ref<number>();
const testingModelId = ref<number>();
const syncingModels = ref(false);
const openedProviderMenuId = ref<number>();
const deleteConfirmProviderId = ref<number>();
let providersRequestSequence = 0;
let modelsRequestSequence = 0;

type ProviderModalMode = 'key' | 'custom';

const providerModalOpen = ref(false);
const providerModalMode = ref<ProviderModalMode>('key');
const providerSaving = ref(false);
const providerFormRef = ref<FormInstance>();
const editingProvider = ref<ModelProvider>();
const providerForm = reactive<ModelProviderPayload>({
  name: '',
  provider_type: 'OPENAI_COMPATIBLE',
  base_url: '',
  api_key: ''
});

const isKeyOnlyModal = computed(() => providerModalMode.value === 'key');
const providerModalTitle = computed(() => {
  if (isKeyOnlyModal.value) {
    return editingProvider.value?.has_api_key ? '修改密钥' : '配置密钥';
  }
  return editingProvider.value ? '编辑自定义供应商' : '添加自定义供应商';
});
const apiKeyPlaceholder = computed(() => {
  if (isKeyOnlyModal.value) {
    return editingProvider.value?.has_api_key ? '请输入新的 API 密钥' : '请输入 API 密钥';
  }
  return editingProvider.value?.has_api_key ? '已配置密钥（留空表示保持原有密钥不变）' : '请输入 API 密钥';
});

const closeProviderOverlays = () => {
  openedProviderMenuId.value = undefined;
  deleteConfirmProviderId.value = undefined;
};

const handleProviderMenuOpenChange = (providerId: number, open: boolean) => {
  if (!open && deleteConfirmProviderId.value === providerId) {
    return;
  }
  openedProviderMenuId.value = open ? providerId : undefined;
  if (!open) {
    deleteConfirmProviderId.value = undefined;
  }
};

const handleProviderDeleteConfirmOpenChange = (providerId: number, open: boolean) => {
  if (open) {
    openedProviderMenuId.value = providerId;
    deleteConfirmProviderId.value = providerId;
  } else {
    closeProviderOverlays();
  }
};

const modelModalOpen = ref(false);
const modelSaving = ref(false);
const modelFormRef = ref<FormInstance>();
const editingModel = ref<AiModelConfig>();
const modelForm = reactive<AiModelPayload>({
  provider_id: 0,
  model_name: ''
});

const providerRules = computed(() => {
  if (isKeyOnlyModal.value) {
    return {
      api_key: [{ required: true, whitespace: true, message: '请输入 API 密钥' }]
    };
  }

  return {
    name: [{ required: true, whitespace: true, message: '请输入名称' }],
    base_url: [
      {
        validator: async (_rule: unknown, value: string) => {
          const trimmed = (value || '').trim();
          if (!trimmed) {
            return Promise.reject(new Error('请输入 API 地址'));
          }
          if (!trimmed.toLowerCase().startsWith('https://')) {
            return Promise.reject(new Error('API 地址必须以 https:// 开头'));
          }
          return Promise.resolve();
        },
        required: true
      }
    ],
    api_key: [
      {
        validator: async (_rule: unknown, value: string) => {
          if (editingProvider.value?.has_api_key && (!value || !value.trim())) {
            return Promise.resolve();
          }
          if (!value || !value.trim()) {
            return Promise.reject(new Error('请输入 API 密钥'));
          }
          return Promise.resolve();
        },
        required: !editingProvider.value?.has_api_key
      }
    ]
  };
});

const modelRules = {
  model_name: [{ required: true, whitespace: true, message: '请输入模型标识' }]
};

const displayedProviders = computed(() => providers.value);
const selectedProvider = computed(() => (
  providers.value.find((item) => item.id === selectedProviderId.value)
));
const modelColumns = computed<TableColumnsType<AiModelConfig>>(() => [
  { title: '模型', key: 'modelName', width: '45%', ellipsis: true },
  { title: '连通性', key: 'testStatus', width: '25%' },
  { title: '操作', key: 'action', width: '30%' }
]);

const pickPreferredProviderId = (list: ModelProvider[]) => {
  if (!list.length) return undefined;
  return list.find((item) => item.has_api_key)?.id || list[0]?.id;
};

const updateProviderModelCount = (providerId: number, count: number) => {
  const target = providers.value.find((item) => item.id === providerId);
  if (target) {
    target.model_count = count;
  }
};

const loadModels = async (providerId?: number) => {
  const requestSequence = ++modelsRequestSequence;
  if (!providerId) {
    models.value = [];
    return;
  }
  const modelList = await getAiModels(providerId);
  if (requestSequence !== modelsRequestSequence) return;
  models.value = modelList;
  updateProviderModelCount(providerId, modelList.length);
};

const loadProviders = async (preferredProviderId?: number, showLoading = false) => {
  const requestSequence = ++providersRequestSequence;
  if (showLoading) {
    loading.value = true;
  }
  try {
    const providerList = await getModelProviders(providerTab.value === 'builtin');
    if (requestSequence !== providersRequestSequence) return;

    const targetId = preferredProviderId ?? selectedProviderId.value;
    const nextProviderId = targetId && providerList.some((item) => item.id === targetId)
      ? targetId
      : pickPreferredProviderId(providerList);

    const modelRequestSequence = ++modelsRequestSequence;
    const nextModels = nextProviderId ? await getAiModels(nextProviderId) : [];
    if (requestSequence !== providersRequestSequence || modelRequestSequence !== modelsRequestSequence) {
      return;
    }

    providers.value = providerList;
    selectedProviderId.value = nextProviderId;
    models.value = nextModels;
    if (nextProviderId) {
      updateProviderModelCount(nextProviderId, nextModels.length);
    }
  } finally {
    if (showLoading && requestSequence === providersRequestSequence) {
      loading.value = false;
    }
  }
};

const selectProvider = (providerId: number) => {
  if (selectedProviderId.value === providerId) return;
  closeProviderOverlays();
  selectedProviderId.value = providerId;
  void loadModels(providerId);
};

const switchProviderTab = (tab: ProviderTab) => {
  if (providerTab.value === tab) return;
  closeProviderOverlays();
  providerTab.value = tab;
  void loadProviders();
};

const openApiKeyModal = (provider: ModelProvider) => {
  closeProviderOverlays();
  providerModalMode.value = 'key';
  editingProvider.value = provider;
  providerForm.api_key = '';
  providerModalOpen.value = true;
  providerFormRef.value?.clearValidate();
};

const openCustomProviderModal = (provider?: ModelProvider) => {
  closeProviderOverlays();
  providerModalMode.value = 'custom';
  editingProvider.value = provider;
  providerForm.name = provider?.name || '';
  providerForm.provider_type = 'OPENAI_COMPATIBLE';
  providerForm.base_url = provider?.base_url || '';
  providerForm.api_key = '';
  providerModalOpen.value = true;
  providerFormRef.value?.clearValidate();
};

const handleSyncModels = async (provider: ModelProvider) => {
  syncingModels.value = true;
  try {
    const synced = await syncAiModels(provider.id);
    if (selectedProviderId.value === provider.id) {
      models.value = synced;
    }
    updateProviderModelCount(provider.id, synced.length);
    message.success(`已同步 ${synced.length} 个可用模型`);
  } finally {
    syncingModels.value = false;
  }
};

const saveProvider = async () => {
  await providerFormRef.value?.validate();
  providerSaving.value = true;
  let shouldAutoSyncBuiltin = false;
  let savedProvider: ModelProvider | undefined;
  try {
    const apiKeyTrimmed = (providerForm.api_key || '').trim();

    if (isKeyOnlyModal.value && editingProvider.value) {
      savedProvider = await updateModelProvider(editingProvider.value.id, {
        api_key: apiKeyTrimmed
      });
      shouldAutoSyncBuiltin = editingProvider.value.builtin;
      message.success('密钥已保存');
    } else {
      const payload: ModelProviderPayload = {
        name: (providerForm.name || '').trim(),
        provider_type: 'OPENAI_COMPATIBLE',
        base_url: (providerForm.base_url || '').trim()
      };
      if (apiKeyTrimmed) {
        payload.api_key = apiKeyTrimmed;
      }
      if (editingProvider.value) {
        savedProvider = await updateModelProvider(editingProvider.value.id, payload);
      } else {
        savedProvider = await createModelProvider(payload);
      }
      message.success('自定义供应商已保存');
    }

    providerTab.value = savedProvider.builtin ? 'builtin' : 'custom';
    providerModalOpen.value = false;
    await loadProviders(savedProvider.id);
  } finally {
    providerSaving.value = false;
  }

  if (shouldAutoSyncBuiltin && savedProvider) {
    try {
      await handleSyncModels(savedProvider);
    } catch {
      // 错误提示已由请求拦截器统一弹出
    }
  }
};

const removeProvider = async (provider: ModelProvider) => {
  closeProviderOverlays();
  await deleteModelProvider(provider.id);
  message.success('自定义供应商已删除');
  await loadProviders();
};

const openModelModal = (model?: AiModelConfig) => {
  editingModel.value = model;
  modelForm.provider_id = model?.provider_id || selectedProvider.value?.id || 0;
  modelForm.model_name = model?.model_name || '';
  modelModalOpen.value = true;
  modelFormRef.value?.clearValidate();
};

const saveModel = async () => {
  await modelFormRef.value?.validate();
  modelSaving.value = true;
  try {
    const modelName = modelForm.model_name.trim();
    if (editingModel.value) {
      await updateAiModel(editingModel.value.id, { model_name: modelName });
    } else {
      await createAiModel({
        provider_id: modelForm.provider_id,
        model_name: modelName
      });
    }
    modelModalOpen.value = false;
    message.success('模型配置已成功保存');
    await loadModels(modelForm.provider_id);
  } finally {
    modelSaving.value = false;
  }
};

const removeModel = async (model: AiModelConfig) => {
  await deleteAiModel(model.id);
  message.success('模型已删除');
  await loadModels(selectedProviderId.value);
};

const handleTest = async (model: AiModelConfig) => {
  testingModelId.value = model.id;
  try {
    const result = await testAiModel(model.id);
    if (result.success) {
      message.success(`「${model.model_name}」连接正常，耗时 ${result.latency_ms}ms`);
    } else {
      message.error(result.message || '连接测试失败，请检查 API 地址与 API 密钥');
    }
    await loadModels(selectedProviderId.value);
  } finally {
    testingModelId.value = undefined;
  }
};

const statusLabel = (status?: string) => status === 'SUCCESS' ? '可用' : status === 'FAILED' ? '异常' : '未测试';

onMounted(() => {
  void loadProviders(undefined, true);
  document.addEventListener('wheel', closeProviderOverlays, { capture: true, passive: true });
  document.addEventListener('scroll', closeProviderOverlays, true);
});

onBeforeUnmount(() => {
  document.removeEventListener('wheel', closeProviderOverlays, true);
  document.removeEventListener('scroll', closeProviderOverlays, true);
});
</script>

<style scoped>
.model-settings-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  color: #1e293b;
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif;
}

.settings-hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 24px 28px;
  border-radius: 14px;
  border: 1px solid #e2e8f0;
  background:
    radial-gradient(circle at 90% 15%, rgba(37, 99, 235, 0.04), transparent 40%),
    linear-gradient(135deg, #ffffff 0%, #f8fafc 100%);
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
}

.settings-eyebrow {
  margin-bottom: 6px;
  color: #3b82f6;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, monospace;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.15em;
}

.hero-left h1 {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: #0f172a;
  letter-spacing: -0.02em;
}

.hero-left p {
  margin: 6px 0 0;
  color: #64748b;
  font-size: 13px;
  max-width: 680px;
}

.security-note {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  background: #ffffff;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.03);
}

.security-icon {
  color: #10b981;
  font-size: 22px;
}

.security-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.security-text strong {
  font-size: 12px;
  color: #0f172a;
}

.security-text span {
  font-size: 11px;
  color: #64748b;
}

/* 工作区布局 */
.settings-workspace {
  border-radius: 14px;
  border: 1px solid #e2e8f0;
  background: #ffffff;
  overflow: hidden;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.02);
}

.model-settings-page.is-embedded {
  padding: 16px;
}

.model-settings-page.is-embedded .settings-workspace {
  height: min(560px, calc(90vh - 97px));
  min-height: 0;
  border: 0;
  border-radius: 0;
  box-shadow: none;
  background: transparent;
}

.model-settings-page.is-embedded .settings-workspace :deep(.ant-spin-nested-loading),
.model-settings-page.is-embedded .settings-workspace :deep(.ant-spin-container) {
  height: 100%;
  min-height: 0;
}

.model-settings-page.is-embedded .workspace-layout {
  height: 100%;
  min-height: 0;
}

.workspace-layout {
  display: grid;
  min-height: 560px;
  grid-template-columns: 290px minmax(0, 1fr);
  gap: 16px;
}

/* 左侧供应商面板 */
.provider-panel {
  min-width: 0;
  min-height: 0;
  height: 100%;
  box-sizing: border-box;
  overflow: hidden;
  padding: 16px 14px;
  border-radius: 10px;
  border: 1px solid #f1f5f9;
  background: #f8fafc;
  display: flex;
  flex-direction: column;
  margin: 0;
}

.panel-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 28px;
  margin-bottom: 12px;
  padding: 0 2px;
}

.provider-tabs {
  display: inline-flex;
  align-items: center;
  height: 28px;
  padding: 2px;
  border-radius: 6px;
  background: #e2e8f0;
  box-sizing: border-box;
}

.provider-tab-btn {
  height: 24px;
  padding: 0 12px;
  border: 0;
  border-radius: 5px;
  background: transparent;
  color: #64748b;
  font-size: 12px;
  font-weight: 600;
  line-height: 24px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.provider-tab-btn:hover {
  color: #0f172a;
}

.provider-tab-btn.is-active {
  background: #ffffff;
  color: #0f172a;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.06);
}

.add-provider-btn {
  height: 28px;
  padding: 0 10px;
  font-size: 12px;
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  background: #0f172a;
  border-color: #0f172a;
  box-shadow: none !important;
}

.add-provider-btn:hover {
  background: #1e293b !important;
  border-color: #1e293b !important;
  box-shadow: none !important;
}

.provider-list {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 2px 2px 0;
  scrollbar-width: thin;
}

.provider-item {
  position: relative;
  border-radius: 8px;
  border: 1px solid #f1f5f9;
  background: #ffffff;
  cursor: pointer;
  transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
}

.provider-item:hover {
  border-color: #cbd5e1;
  box-shadow: 0 4px 12px rgba(15, 23, 42, 0.05);
  transform: translateY(-1px);
}

.provider-item.is-active {
  border-color: #0f172a;
  background: #ffffff;
  box-shadow: 0 3px 10px rgba(15, 23, 42, 0.08), 0 1px 2px rgba(0, 0, 0, 0.04);
}

.provider-card-inner {
  padding: 10px 12px;
}

.provider-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.provider-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  flex: 1;
}

.brand-avatar {
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  color: #0f172a;
  background: transparent;
  border: none;
  box-shadow: none;
  flex-shrink: 0;
}

.brand-info {
  min-width: 0;
  flex: 1;
}

.brand-name {
  font-size: 13px;
  font-weight: 600;
  color: #0f172a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.provider-header-right {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}

.provider-model-count {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background: #f1f5f9;
  color: #64748b;
  font-size: 11px;
  font-weight: 500;
  line-height: 18px;
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.provider-item.is-active .provider-model-count {
  background: #e2e8f0;
  color: #334155;
}

.provider-actions {
  display: flex;
  align-items: center;
  opacity: 0.6;
  transition: opacity 0.2s;
}

.provider-item:hover .provider-actions {
  opacity: 1;
}

.more-btn {
  background: transparent;
  border: 0;
  color: #64748b;
  cursor: pointer;
  padding: 3px;
  border-radius: 4px;
  display: grid;
  place-items: center;
}

.more-btn:hover {
  background: #f1f5f9;
  color: #0f172a;
}

.provider-delete-menu-item {
  margin: -5px -12px;
  padding: 5px 12px;
}

.provider-delete-trigger {
  width: 100%;
}

.provider-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 0;
  min-height: 240px;
}

/* 右侧模型面板 */
.model-panel {
  min-width: 0;
  min-height: 0;
  height: 100%;
  box-sizing: border-box;
  padding: 16px 0 0;
  background: #ffffff;
  display: flex;
  flex-direction: column;
}

.model-panel.is-welcome {
  padding-top: 0;
}

/* 右侧顶部操作工具栏 */
.model-toolbar {
  flex: 0 0 28px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 28px;
  margin-bottom: 12px;
}

.provider-connection-summary {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  overflow: hidden;
  color: #64748b;
  font-size: 12px;
}

.connection-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  flex-shrink: 0;
  white-space: nowrap;
}

.connection-meta-url {
  flex: 0 1 auto;
}

.connection-label {
  flex-shrink: 0;
  color: #475569;
  font-weight: 600;
}

.connection-value {
  min-width: 0;
  padding: 3px 7px;
  overflow: hidden;
  border: 1px solid #e2e8f0;
  border-radius: 5px;
  background: #f8fafc;
  color: #334155;
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, monospace;
  font-size: 11px;
  line-height: 1.2;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.connection-url {
  display: block;
  max-width: 360px;
}

.connection-key {
  flex-shrink: 0;
}

.connection-divider {
  width: 1px;
  height: 16px;
  flex-shrink: 0;
  background: #e2e8f0;
}

.connection-status-dot {
  width: 6px;
  height: 6px;
  flex-shrink: 0;
  border-radius: 50%;
  background: #cbd5e1;
}

.connection-status-dot.is-configured {
  background: #10b981;
}

.add-model-btn-wrap {
  display: inline-flex;
  flex-shrink: 0;
}

.add-model-dropdown-arrow {
  font-size: 10px;
  margin-left: 1px;
}

.add-model-btn {
  flex-shrink: 0;
  height: 28px;
  padding: 0 10px;
  font-size: 12px;
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  background: #0f172a;
  border-color: #0f172a;
  box-shadow: none !important;
}

.add-model-btn:hover:not(:disabled) {
  background: #1e293b !important;
  border-color: #1e293b !important;
  box-shadow: none !important;
}

.key-only-form-item {
  margin-top: 8px;
  margin-bottom: 4px;
}

.model-empty-welcome {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid #f1f5f9;
  border-radius: 10px;
  box-sizing: border-box;
  min-height: 0;
}

/* 模型表格 */
.model-table-container {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.modern-model-table {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.modern-model-table :deep(.ant-table-wrapper),
.modern-model-table :deep(.ant-spin-nested-loading),
.modern-model-table :deep(.ant-spin-container),
.modern-model-table :deep(.ant-table) {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.modern-model-table :deep(.ant-table-container) {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  border: 1px solid #f1f5f9;
  border-radius: 10px;
  overflow: hidden;
  box-sizing: border-box;
}

.modern-model-table :deep(.ant-table-body) {
  flex: 1;
  min-height: 0;
  max-height: none !important;
  overflow-y: auto !important;
}

.modern-model-table :deep(.ant-table-empty .ant-table-body) {
  overflow-y: hidden !important;
}

.modern-model-table :deep(.ant-table-empty .ant-table-body > table) {
  height: 100%;
}

.modern-model-table :deep(.ant-table-placeholder) {
  height: 100%;
}

.modern-model-table :deep(.ant-table-placeholder > .ant-table-cell) {
  vertical-align: middle !important;
  text-align: center;
  padding: 0 !important;
  border-bottom: 0 !important;
}

.modern-model-table :deep(.ant-table-thead > tr > th) {
  background: #f1f5f9 !important;
  color: #334155 !important;
  font-weight: 600;
  font-size: 13px;
  padding: 12px 14px;
  border-bottom: 1px solid #e2e8f0;
  white-space: nowrap !important;
}

.modern-model-table :deep(.ant-table-tbody > tr:not(.ant-table-placeholder) > td) {
  padding: 12px 14px;
  border-bottom: 1px solid #f1f5f9 !important;
  transition: background 0.15s;
}

.modern-model-table :deep(.ant-table-tbody > tr:not(.ant-table-placeholder):hover > td),
.modern-model-table :deep(.ant-table-tbody > tr:not(.ant-table-placeholder) > td.ant-table-cell-row-hover) {
  background: #fafcff !important;
  transition: none !important;
}

.modern-model-table :deep(.ant-table-tbody > tr.ant-table-placeholder > td),
.modern-model-table :deep(.ant-table-tbody > tr.ant-table-placeholder:hover > td),
.modern-model-table :deep(.ant-table-tbody > tr.ant-table-placeholder > td.ant-table-cell-row-hover) {
  background: transparent !important;
}

/* 表格单元格定制 */
.model-name-text {
  font-size: 13px;
  font-weight: 700;
  color: #0f172a;
}

.model-code-tag {
  font-family: 'JetBrains Mono', 'SFMono-Regular', Consolas, monospace;
  font-size: 11px;
  color: #64748b;
}

.model-table-text {
  color: #475569;
  font-size: 12px;
  font-weight: 400;
}

/* 表格操作按钮 */
.table-action-btns {
  display: flex;
  align-items: center;
  gap: 2px;
  white-space: nowrap;
}

.modern-model-table :deep(.ant-table-tbody > tr > td .ant-btn-link.action-btn) {
  padding: 0 10px !important;
  font-size: 12px !important;
  font-weight: 400 !important;
  height: 24px !important;
  line-height: 22px !important;
  border: 1px solid #e2e8f0 !important;
  border-radius: 4px !important;
  background: transparent !important;
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.modern-model-table :deep(.ant-table-tbody > tr > td .ant-btn-link.action-test),
.modern-model-table :deep(.ant-table-tbody > tr > td .ant-btn-link.action-edit) {
  color: #64748b !important;
  border-color: #e2e8f0 !important;
}

.modern-model-table :deep(.ant-table-tbody > tr > td .ant-btn-link.action-test:hover),
.modern-model-table :deep(.ant-table-tbody > tr > td .ant-btn-link.action-edit:hover) {
  color: #334155 !important;
  border-color: #cbd5e1 !important;
  background: #f8fafc !important;
}

.modern-model-table :deep(.ant-table-tbody > tr > td .ant-btn-link.action-delete) {
  color: #f87171 !important;
  border-color: transparent !important;
  padding: 0 6px !important;
}

.modern-model-table :deep(.ant-table-tbody > tr > td .ant-btn-link.action-delete:hover) {
  color: #ef4444 !important;
  border-color: transparent !important;
  background: #fef2f2 !important;
}

.table-empty-box {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100%;
  width: 100%;
  padding: 24px 0;
  box-sizing: border-box;
}

/* 弹窗表单通用美化 */
.modal-form-intro {
  margin-top: -8px;
  margin-bottom: 20px;
  font-size: 12px;
  color: #64748b;
  border-bottom: 1px solid #f1f5f9;
  padding-bottom: 12px;
}

.form-row-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 16px;
}

.form-hint-info {
  margin-top: 6px;
  font-size: 12px;
  color: #64748b;
}

.form-hint-info code {
  background: #f1f5f9;
  padding: 1px 4px;
  border-radius: 4px;
  font-family: monospace;
}

.model-select-row {
  display: flex;
  align-items: center;
  gap: 4px;
  width: 100%;
}

.model-identifier-select {
  min-width: 0;
  flex: 1;
}

.refresh-model-btn {
  flex: 0 0 32px;
  width: 32px;
  padding: 0 !important;
  border: 0 !important;
  box-shadow: none !important;
}

.refresh-model-btn:hover,
.refresh-model-btn:focus,
.refresh-model-btn:active {
  background: transparent !important;
}

.clear-key-wrapper {
  margin-top: 8px;
}

@media (max-width: 960px) {
  .workspace-layout {
    grid-template-columns: 1fr;
  }
  .provider-panel {
    border-right: 0;
    border-bottom: 1px solid #f1f5f9;
  }
  .provider-list {
    max-height: 240px;
  }
}
</style>
