<template>
  <a-modal
    :visible="visible"
    title="投资组合管理"
    :footer="null"
    width="840px"
    centered
    wrap-class-name="portfolio-manage-modal-wrap"
    @cancel="emit('update:visible', false)"
  >
    <div class="portfolio-manage-header">
      <span class="manage-sub-title">创建和管理您的投资组合，一个组合可以关联多个券商账户。</span>
      <button class="btn-black-create" @click="openPortfolioFormModal()">
        <span class="plus-icon">+</span>
        <span>新建组合</span>
      </button>
    </div>

    <a-table
      :columns="portfolioColumns"
      :data-source="portfolioList"
      :loading="loading"
      row-key="id"
      :pagination="false"
      size="middle"
      class="clean-mgmt-table"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.dataIndex === 'name'">
          <span class="name-text">{{ record.name }}</span>
        </template>

        <template v-else-if="column.dataIndex === 'benchmark'">
          <span class="text-muted">{{ formatBenchmark(record.benchmarkCode) }}</span>
        </template>

        <template v-else-if="column.dataIndex === 'defaultPortfolio'">
          <a-switch
            size="small"
            class="default-switch"
            :checked="isDefaultPortfolio(record)"
            :disabled="isDefaultPortfolio(record) || settingDefaultId !== null"
            :loading="settingDefaultId === record.id"
            :title="isDefaultPortfolio(record) ? '当前默认组合' : '点击设为默认组合'"
            @change="(checked: boolean | string | number) => checked && handleSetDefaultPortfolio(record)"
          />
        </template>

        <template v-else-if="column.dataIndex === 'createTime'">
          <span class="time-text">{{ record.createTime || record.createdAt || '--' }}</span>
        </template>

        <template v-else-if="column.dataIndex === 'action'">
          <div class="action-btn-group">
            <button class="table-op-btn op-edit" @click="openPortfolioFormModal(record)">
              编辑
            </button>
            <button
              v-if="isDefaultPortfolio(record)"
              class="table-op-btn op-delete"
              disabled
              title="默认组合不允许删除，请先将其他组合设为默认"
            >
              删除
            </button>
            <a-popconfirm
              v-else
              title="确定要删除该组合及关联的账户和持仓数据吗？"
              ok-text="删除"
              cancel-text="取消"
              ok-type="danger"
              @confirm="handleDeletePortfolio(record.id)"
            >
              <button class="table-op-btn op-delete">
                删除
              </button>
            </a-popconfirm>
          </div>
        </template>
      </template>
    </a-table>
  </a-modal>

  <!-- 新建 / 编辑组合弹窗 -->
  <a-modal
    :visible="portfolioFormVisible"
    :title="editingPortfolio ? '编辑投资组合' : '新建投资组合'"
    :confirm-loading="portfolioSubmitting"
    width="460px"
    centered
    wrap-class-name="mgmt-form-modal-wrap"
    ok-text="确认"
    cancel-text="取消"
    @ok="handleSavePortfolio"
    @cancel="portfolioFormVisible = false"
  >
    <a-form ref="portfolioFormRef" :model="portfolioForm" :rules="portfolioRules" layout="vertical">
      <a-form-item label="组合名称" name="name">
        <a-input v-model:value="portfolioForm.name" :maxlength="30" placeholder="如 默认组合" />
      </a-form-item>
      <a-form-item
        label="本位币"
        name="baseCurrency"
        :extra="editingPortfolio ? '组合创建后不支持修改本位币，如需其他币种请新建组合' : undefined"
      >
        <a-select v-model:value="portfolioForm.baseCurrency" :disabled="!!editingPortfolio">
          <a-select-option value="CNY">人民币 (CNY)</a-select-option>
          <a-select-option value="USD">美元 (USD)</a-select-option>
          <a-select-option value="HKD">港币 (HKD)</a-select-option>
        </a-select>
      </a-form-item>
      <a-form-item label="基准指数" name="benchmarkCode">
        <a-select
          v-model:value="portfolioForm.benchmarkCode"
          placeholder="请选择基准指数（选填）"
          allow-clear
          show-search
          :filter-option="filterBenchmarkOption"
        >
          <a-select-opt-group v-for="group in BENCHMARK_GROUPS" :key="group.label" :label="group.label">
            <a-select-option
              v-for="item in group.options"
              :key="item.value"
              :value="item.value"
              :label="`${item.name} (${item.value})`"
            >
              {{ item.name }} ({{ item.value }})
            </a-select-option>
          </a-select-opt-group>
        </a-select>
      </a-form-item>
    </a-form>
  </a-modal>
</template>

<script lang="ts" setup>
import { ref, reactive } from 'vue';
import { message } from 'ant-design-vue';
import type { FormInstance, TableColumnType } from 'ant-design-vue';
import type {
  UserPortfolioVO,
  PortfolioCreateRequest
} from '@/types/portfolio';
import {
  createPortfolio,
  updatePortfolio,
  setDefaultPortfolio,
  deletePortfolio
} from '@/api/portfolio';

defineProps<{
  visible: boolean;
  portfolioList: UserPortfolioVO[];
  loading: boolean;
}>();

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void;
  (e: 'refresh'): void;
}>();

const portfolioColumns: TableColumnType<UserPortfolioVO>[] = [
  { title: '组合名称', dataIndex: 'name', key: 'name', width: 180 },
  { title: '本位币', dataIndex: 'baseCurrency', key: 'baseCurrency', width: 80 },
  { title: '基准指数', dataIndex: 'benchmark', key: 'benchmark', width: 165 },
  { title: '默认组合', dataIndex: 'defaultPortfolio', key: 'defaultPortfolio', width: 90, align: 'center' },
  { title: '创建时间', dataIndex: 'createTime', key: 'createTime', width: 165 },
  { title: '操作', dataIndex: 'action', key: 'action', width: 130, align: 'center' }
];

const isDefaultPortfolio = (portfolio: UserPortfolioVO) =>
  portfolio.isDefault === 1 || Boolean(portfolio.defaultPortfolio);

const BENCHMARK_GROUPS = [
  {
    label: 'A股核心指数',
    options: [
      { value: 'sh000300', name: '沪深300' },
      { value: 'sh000905', name: '中证500' },
      { value: 'sh000001', name: '上证指数' },
      { value: 'sz399006', name: '创业板指' }
    ]
  },
  {
    label: '港股 / 美股指数',
    options: [
      { value: 'HSI', name: '恒生指数' },
      { value: 'HSTECH', name: '恒生科技' },
      { value: 'SPX', name: '标普500' },
      { value: 'NDX', name: '纳斯达克100' }
    ]
  }
];

const BENCHMARK_NAME_MAP: Record<string, string> = Object.fromEntries(
  BENCHMARK_GROUPS.flatMap(g => g.options.map(item => [item.value.toLowerCase(), item.name]))
);

const formatBenchmark = (code?: string) => {
  if (!code) return '--';
  const normalized = code.trim().toLowerCase();
  const matchedName =
    BENCHMARK_NAME_MAP[normalized] ||
    BENCHMARK_NAME_MAP[`sh${normalized}`] ||
    BENCHMARK_NAME_MAP[`sz${normalized}`];
  return matchedName ? `${matchedName} (${code})` : code;
};

const filterBenchmarkOption = (input: string, option?: { value?: string; label?: string }) => {
  const keyword = input.trim().toLowerCase();
  if (!keyword) return true;
  return (
    String(option?.label || '').toLowerCase().includes(keyword) ||
    String(option?.value || '').toLowerCase().includes(keyword)
  );
};

const portfolioFormVisible = ref(false);
const portfolioSubmitting = ref(false);
const editingPortfolio = ref<UserPortfolioVO | null>(null);
const portfolioFormRef = ref<FormInstance>();
const portfolioForm = reactive<PortfolioCreateRequest>({
  name: '',
  baseCurrency: 'CNY',
  benchmarkCode: undefined
});

const portfolioRules = {
  name: [
    { required: true, message: '请输入组合名称', trigger: 'blur' },
    { max: 30, message: '组合名称不能超过30个字符', trigger: 'blur' }
  ]
};

const openPortfolioFormModal = (portfolio?: UserPortfolioVO) => {
  editingPortfolio.value = portfolio || null;
  if (portfolio) {
    portfolioForm.name = portfolio.name;
    portfolioForm.baseCurrency = portfolio.baseCurrency || 'CNY';
    portfolioForm.benchmarkCode = portfolio.benchmarkCode || undefined;
  } else {
    portfolioForm.name = '';
    portfolioForm.baseCurrency = 'CNY';
    portfolioForm.benchmarkCode = undefined;
  }
  portfolioFormVisible.value = true;
};

const handleSavePortfolio = async () => {
  try {
    await portfolioFormRef.value?.validate();
    portfolioSubmitting.value = true;
    if (editingPortfolio.value) {
      await updatePortfolio({
        id: editingPortfolio.value.id,
        name: portfolioForm.name,
        benchmarkCode: portfolioForm.benchmarkCode || ''
      });
      message.success('组合修改成功');
    } else {
      await createPortfolio({
        name: portfolioForm.name,
        baseCurrency: portfolioForm.baseCurrency,
        benchmarkCode: portfolioForm.benchmarkCode || ''
      });
      message.success('组合创建成功');
    }
    portfolioFormVisible.value = false;
    emit('refresh');
  } catch (err: any) {
    if (!err?.handled && err?.message) message.error(err.message);
  } finally {
    portfolioSubmitting.value = false;
  }
};

const settingDefaultId = ref<number | null>(null);

const handleSetDefaultPortfolio = async (portfolio: UserPortfolioVO) => {
  settingDefaultId.value = portfolio.id;
  try {
    await setDefaultPortfolio(portfolio.id);
    message.success('已设为默认组合');
    emit('refresh');
  } catch (err: any) {
    if (!err?.handled) message.error(err?.message || '设置失败');
  } finally {
    settingDefaultId.value = null;
  }
};

const handleDeletePortfolio = async (portfolioId: number) => {
  try {
    await deletePortfolio(portfolioId);
    message.success('组合已删除');
    emit('refresh');
  } catch (err: any) {
    if (!err?.handled) message.error(err?.message || '删除失败');
  }
};
</script>

<style scoped>
.portfolio-manage-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
  gap: 12px;
}

.manage-sub-title {
  font-size: 12px;
  color: #64748b;
}

.btn-black-create {
  background: #0f172a;
  color: #ffffff;
  border: none;
  border-radius: 6px;
  padding: 5px 14px;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 4px;
  transition: background 0.15s;
  flex-shrink: 0;
}

.btn-black-create:hover {
  background: #1e293b;
}

.plus-icon {
  font-size: 14px;
  font-weight: bold;
}

.portfolio-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.name-text {
  font-weight: 600;
  color: #0f172a;
  font-size: 13px;
}

.default-badge {
  font-size: 11px;
  background: #f1f5f9;
  color: #64748b;
  padding: 1px 6px;
  border-radius: 4px;
}

.time-text {
  font-family: 'DIN Alternate', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
  font-size: 12px;
  color: #64748b;
}

.text-muted {
  color: #64748b;
  font-size: 12px;
}

.action-btn-group {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
}

.table-op-btn {
  padding: 2px 10px;
  font-size: 12px;
  border-radius: 4px;
  background: #ffffff;
  cursor: pointer;
  transition: all 0.15s ease;
  line-height: 18px;
}

.op-edit {
  border: 1px solid #e2e8f0;
  color: #0f172a;
}

.op-edit:hover {
  background: #f8fafc;
  border-color: #cbd5e1;
}

.op-delete {
  border: 1px solid #fecaca;
  color: #ef4444;
}

.op-delete:hover:not(:disabled) {
  background: #fef2f2;
  border-color: #fca5a5;
}

.op-delete:disabled {
  border-color: #e2e8f0;
  color: #cbd5e1;
  background: #f8fafc;
  cursor: not-allowed;
}

:deep(.default-switch.ant-switch-checked) {
  background-color: #0f172a;
}

:deep(.default-switch.ant-switch-checked.ant-switch-disabled) {
  opacity: 0.72;
}

:deep(.clean-mgmt-table .ant-table) {
  background: transparent;
}

:deep(.clean-mgmt-table .ant-table-tbody > tr) {
  transition: none !important;
}

:deep(.clean-mgmt-table .ant-table-thead > tr > th) {
  background: #f1f5f9 !important;
  color: #334155;
  font-size: 12px;
  font-weight: 600;
  padding: 10px 12px;
  border-bottom: 1px solid #e2e8f0;
}

:deep(.clean-mgmt-table .ant-table-tbody > tr > td) {
  padding: 10px 12px;
  border-bottom: 1px solid #f8fafc;
  background: #ffffff !important;
  transition: none !important;
}

:deep(.clean-mgmt-table .ant-table-tbody > tr:hover > td),
:deep(.clean-mgmt-table .ant-table-tbody > tr > td.ant-table-cell-row-hover) {
  background: #f8fafc !important;
  transition: none !important;
}
</style>
