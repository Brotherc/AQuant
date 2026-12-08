<template>
  <div class="account-manager-cards">
    <!-- 券商账户管理卡片 -->
    <div class="mgmt-card account-mgmt-card">
      <div class="mgmt-header">
        <button class="btn-black-create" @click="openAccountModal()">
          <span class="plus-icon">+</span>
          <span>添加券商账户</span>
        </button>
      </div>

      <a-table
        :columns="accountColumns"
        :data-source="accounts"
        :loading="loading"
        row-key="id"
        :pagination="false"
        size="middle"
        class="clean-mgmt-table"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'accountType'">
            <span class="account-type-tag">
              {{ ACCOUNT_TYPE_LABELS[record.accountType as AccountType] || '证券账户' }}
            </span>
          </template>

          <template v-else-if="column.dataIndex === 'brokerCode'">
            <span class="text-muted">{{ record.brokerCode || getBrokerCode(record.brokerName) }}</span>
          </template>

          <template v-else-if="column.dataIndex === 'syncMode'">
            <span class="text-muted">
              {{ SYNC_MODE_LABELS[record.syncMode as SyncMode] || '手动导入' }}
            </span>
          </template>

          <template v-else-if="column.dataIndex === 'cashBalance'">
            <span class="cash-balance-text">{{ formatAccountCash(record.id) }}</span>
          </template>

          <template v-else-if="column.dataIndex === 'action'">
            <div class="action-btn-group">
              <button class="table-op-btn op-edit" @click="openCashModal(record)">
                调整资金
              </button>
              <button class="table-op-btn op-edit" @click="openAccountModal(record)">
                编辑
              </button>
              <a-popconfirm
                title="确定要删除该券商账户吗？"
                ok-text="删除"
                cancel-text="取消"
                ok-type="danger"
                @confirm="handleDeleteAccount(record.id)"
              >
                <button class="table-op-btn op-delete">
                  删除
                </button>
              </a-popconfirm>
            </div>
          </template>
        </template>
      </a-table>
    </div>

    <!-- 券商账户弹窗 -->
    <a-modal
      :visible="accountModalVisible"
      :title="editingAccount ? '编辑券商账户' : '添加券商账户'"
      :confirm-loading="accountSubmitting"
      width="460px"
      centered
      wrap-class-name="mgmt-form-modal-wrap"
      ok-text="确认"
      cancel-text="取消"
      @ok="handleSaveAccount"
      @cancel="accountModalVisible = false"
    >
      <a-form ref="accountFormRef" :model="accountForm" :rules="accountRules" layout="vertical">
        <a-form-item label="券商机构" name="brokerCode">
          <a-select
            v-model:value="accountForm.brokerCode"
            :disabled="Boolean(editingAccount)"
            placeholder="请选择券商或基金平台"
            show-search
            :filter-option="filterBrokerOption"
            @change="handleBrokerChange"
          >
            <a-select-opt-group v-for="group in brokerGroups" :key="group.label" :label="group.label">
              <a-select-option
                v-for="item in group.options"
                :key="item.code"
                :value="item.code"
                :label="`${item.name} ${item.code}`"
              >
                {{ item.name }}
                <span class="broker-option-code">({{ item.code }})</span>
              </a-select-option>
            </a-select-opt-group>
          </a-select>
        </a-form-item>
        <a-form-item label="券商代码">
          <a-input
            :value="accountForm.brokerCode"
            disabled
            placeholder="随券商机构自动填充"
          />
        </a-form-item>
        <a-form-item label="账户类型" name="accountType">
          <a-select v-model:value="accountForm.accountType" :disabled="Boolean(editingAccount)">
            <a-select-option
              v-for="opt in availableAccountTypes"
              :key="opt.value"
              :value="opt.value"
            >
              {{ opt.label }}
            </a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item label="同步方式" name="syncMode">
          <a-select v-model:value="accountForm.syncMode">
            <a-select-option
              v-for="opt in availableSyncModes"
              :key="opt.value"
              :value="opt.value"
            >
              {{ opt.label }}
            </a-select-option>
          </a-select>
          <p v-if="accountForm.syncMode !== 'MANUAL'" class="sync-mode-hint">
            选择自动同步的账户，需先在右上角用户菜单配置对应渠道的交易 Cookie / 客户端服务
          </p>
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 调整现金余额弹窗 -->
    <a-modal
      :visible="cashModalVisible"
      :title="`调整资金${cashTargetAccount ? ' · ' + (cashTargetAccount.brokerName || cashTargetAccount.accountName) : ''}`"
      :confirm-loading="cashSubmitting"
      width="420px"
      centered
      wrap-class-name="mgmt-form-modal-wrap"
      ok-text="保存"
      cancel-text="取消"
      @ok="handleSaveCash"
      @cancel="cashModalVisible = false"
    >
      <a-form ref="cashFormRef" :model="cashForm" :rules="cashRules" layout="vertical" style="margin-top: 8px;">
        <a-form-item :label="`最新现金余额 (${resolvedBaseCurrency})`" name="totalBalance">
          <a-input-number
            v-model:value="cashForm.totalBalance"
            :min="0"
            :step="1000"
            :precision="2"
            style="width: 100%;"
            placeholder="输入当前现金总余额"
          />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script lang="ts" setup>
import { ref, reactive, computed, onMounted } from 'vue';
import { message } from 'ant-design-vue';
import type { FormInstance, TableColumnType } from 'ant-design-vue';
import type {
  BrokerOption,
  BrokerAccountVO,
  PortfolioCashVO,
  AccountType,
  BrokerAccountCreateRequest
} from '@/types/portfolio';
import { ACCOUNT_TYPE_LABELS, SYNC_MODE_LABELS } from '@/types/portfolio';
import type { SyncMode } from '@/types/portfolio';
import {
  getBrokerList,
  createAccount,
  updateAccount,
  deleteAccount,
  saveCash
} from '@/api/portfolio';

const props = defineProps<{
  currentPortfolioId?: number;
  baseCurrency?: string;
  accounts: BrokerAccountVO[];
  cashList: PortfolioCashVO[];
  loading: boolean;
}>();

const resolvedBaseCurrency = computed(() => (props.baseCurrency || 'CNY').toUpperCase());

const emit = defineEmits<{
  (e: 'refresh'): void;
}>();

const accountColumns: TableColumnType<BrokerAccountVO>[] = [
  { title: '券商机构', dataIndex: 'brokerName', key: 'brokerName', width: 160 },
  { title: '账户类型', dataIndex: 'accountType', key: 'accountType', width: 120 },
  { title: '券商代码', dataIndex: 'brokerCode', key: 'brokerCode', width: 110 },
  { title: '同步方式', dataIndex: 'syncMode', key: 'syncMode', width: 160 },
  { title: '现金余额', dataIndex: 'cashBalance', key: 'cashBalance', width: 160 },
  { title: '操作', dataIndex: 'action', key: 'action', width: 210, align: 'center' }
];

const ALL_ACCOUNT_TYPE_OPTIONS: { value: AccountType; label: string }[] = [
  { value: 'SECURITIES', label: '证券账户' },
  { value: 'FUND', label: '基金账户' },
  { value: 'MARGIN', label: '信用/两融账户' },
  { value: 'FUTURES', label: '期货账户' }
];

const ALL_SYNC_MODE_OPTIONS: { value: SyncMode; label: string }[] = [
  { value: 'MANUAL', label: '手动导入（交割单文件）' },
  { value: 'EM_WEB', label: '网页交易自动同步（东财 jywg）' },
  { value: 'EASYTRADER', label: '客户端自动化（easytrader）' }
];

const brokerOptions = ref<BrokerOption[]>([]);

const brokerGroups = computed(() => {
  const grouped = new Map<string, BrokerOption[]>();
  for (const item of brokerOptions.value) {
    const label = item.category || '其他';
    if (!grouped.has(label)) {
      grouped.set(label, []);
    }
    grouped.get(label)!.push(item);
  }
  return Array.from(grouped.entries()).map(([label, options]) => ({ label, options }));
});

const loadBrokerOptions = async () => {
  try {
    brokerOptions.value = await getBrokerList();
  } catch {
    brokerOptions.value = [];
  }
};

onMounted(() => {
  void loadBrokerOptions();
});

const findBrokerOption = (code?: string): BrokerOption | undefined => {
  if (!code) return undefined;
  const upper = code.trim().toUpperCase();
  const normalized = upper === 'EASTMONEY' ? 'EM' : upper;
  return brokerOptions.value.find(item => item.code === normalized);
};

// 账户表单
const accountModalVisible = ref(false);
const accountSubmitting = ref(false);
const editingAccount = ref<BrokerAccountVO | null>(null);
const accountFormRef = ref<FormInstance>();
const accountForm = reactive<BrokerAccountCreateRequest>({
  portfolioId: 0,
  brokerCode: '',
  accountType: 'SECURITIES',
  syncMode: 'MANUAL'
});

const currentBroker = computed<BrokerOption | undefined>(() => findBrokerOption(accountForm.brokerCode));

const availableAccountTypes = computed(() => {
  const allowed = new Set<AccountType>(currentBroker.value?.accountTypes || ['SECURITIES', 'MARGIN', 'FUND']);
  if (accountForm.accountType) allowed.add(accountForm.accountType as AccountType);
  return ALL_ACCOUNT_TYPE_OPTIONS.filter(opt => allowed.has(opt.value));
});

const availableSyncModes = computed(() => {
  const allowed = new Set<SyncMode>(currentBroker.value?.syncModes || ['MANUAL', 'EASYTRADER']);
  if (accountForm.syncMode) allowed.add(accountForm.syncMode as SyncMode);
  return ALL_SYNC_MODE_OPTIONS.filter(opt => allowed.has(opt.value));
});

const accountRules = {
  brokerCode: [{ required: true, message: '请选择券商机构', trigger: 'change' }]
};

const filterBrokerOption = (input: string, option?: { label?: string; value?: string }) => {
  const keyword = input.trim().toLowerCase();
  if (!keyword) return true;
  return (
    String(option?.label || '').toLowerCase().includes(keyword) ||
    String(option?.value || '').toLowerCase().includes(keyword)
  );
};

const handleBrokerChange = (code: unknown) => {
  const matched = findBrokerOption(String(code || ''));
  if (!matched) return;
  accountForm.brokerCode = matched.code;
  accountForm.accountType = matched.defaultAccountType;
  accountForm.syncMode = matched.defaultSyncMode;
};

const openAccountModal = async (acc?: BrokerAccountVO) => {
  if (brokerOptions.value.length === 0) {
    await loadBrokerOptions();
  }
  editingAccount.value = acc || null;
  if (acc) {
    accountForm.portfolioId = acc.portfolioId;
    accountForm.brokerCode = findBrokerOption(acc.brokerCode)?.code || acc.brokerCode || '';
    accountForm.accountType = acc.accountType || 'SECURITIES';
    accountForm.syncMode = acc.syncMode || 'MANUAL';
  } else {
    accountForm.portfolioId = props.currentPortfolioId || 0;
    const defaultCode = brokerOptions.value[0]?.code || 'EM';
    handleBrokerChange(defaultCode);
  }
  accountModalVisible.value = true;
  accountFormRef.value?.clearValidate();
};

const handleSaveAccount = async () => {
  try {
    await accountFormRef.value?.validate();
    accountSubmitting.value = true;
    const editing = editingAccount.value;
    if (editing) {
      await updateAccount({
        id: editing.id,
        syncMode: accountForm.syncMode || 'MANUAL'
      });
      message.success('账户修改成功');
    } else {
      await createAccount({
        portfolioId: props.currentPortfolioId || 1,
        brokerCode: accountForm.brokerCode,
        accountType: accountForm.accountType,
        syncMode: accountForm.syncMode
      });
      message.success('券商账户创建成功');
    }
    accountModalVisible.value = false;
    emit('refresh');
  } catch (err: any) {
    if (!err?.handled && err?.message) message.error(err.message);
  } finally {
    accountSubmitting.value = false;
  }
};

const handleDeleteAccount = async (accountId: number) => {
  try {
    await deleteAccount(accountId);
    message.success('券商账户已删除');
    emit('refresh');
  } catch (err: any) {
    if (!err?.handled) message.error(err?.message || '删除失败');
  }
};

const getBrokerCode = (name?: string): string => {
  if (!name) return '-';
  const trimmed = name.trim();
  return brokerOptions.value.find(p => p.name === trimmed || trimmed.includes(p.name.replace(/证券$/, '')))?.code || '-';
};

// 现金余额展示与调整弹窗
const cashModalVisible = ref(false);
const cashSubmitting = ref(false);
const cashTargetAccount = ref<BrokerAccountVO | null>(null);
const cashFormRef = ref<FormInstance>();
const cashForm = reactive<{ totalBalance?: number }>({
  totalBalance: undefined
});

const cashRules = {
  totalBalance: [{ required: true, message: '请输入现金余额', trigger: 'blur' }]
};

const formatMoney = (val?: number | null): string => {
  if (val === undefined || val === null || isNaN(val)) return '0.00';
  return Number(val).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  });
};

const formatAccountCash = (accountId: number): string => {
  const items = (props.cashList || []).filter(item => item.accountId === accountId);
  if (!items.length) return '--';
  if (items.length === 1) {
    const first = items[0]!;
    const amount = first.totalBalance ?? first.balance ?? 0;
    return `${formatMoney(amount)} ${first.currency || 'CNY'}`;
  }
  return items
    .map(item => `${formatMoney(item.totalBalance ?? item.balance ?? 0)} ${item.currency || 'CNY'}`)
    .join(' / ');
};

const openCashModal = (acc: BrokerAccountVO) => {
  cashTargetAccount.value = acc;
  const matched = (props.cashList || []).find(
    item => item.accountId === acc.id && (item.currency || 'CNY').toUpperCase() === resolvedBaseCurrency.value
  );
  cashForm.totalBalance = matched ? Number(matched.totalBalance ?? matched.balance ?? 0) : undefined;
  cashModalVisible.value = true;
  cashFormRef.value?.clearValidate();
};

const handleSaveCash = async () => {
  if (!cashTargetAccount.value) return;
  try {
    await cashFormRef.value?.validate();
    cashSubmitting.value = true;
    await saveCash({
      accountId: cashTargetAccount.value.id,
      currency: resolvedBaseCurrency.value,
      totalBalance: Number(cashForm.totalBalance ?? 0)
    });
    message.success('现金余额已更新');
    cashModalVisible.value = false;
    emit('refresh');
  } catch (err: any) {
    if (!err?.handled && err?.message) message.error(err.message);
  } finally {
    cashSubmitting.value = false;
  }
};
</script>

<style scoped>
.account-manager-cards {
  display: flex;
  flex-direction: column;
}

.mgmt-card {
  background: #ffffff;
  border-radius: 10px;
  padding: 18px 20px;
  border: 1px solid #f1f5f9;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.02);
}

.mgmt-header {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  margin-bottom: 14px;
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

.account-type-tag {
  font-size: 11px;
  background: #f8fafc;
  color: #475569;
  padding: 2px 8px;
  border-radius: 4px;
  border: 1px solid #e2e8f0;
}

.text-muted {
  color: #94a3b8;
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

.op-more {
  border: 1px solid #e2e8f0;
  color: #64748b;
  padding: 2px 6px;
}

.op-delete {
  border: 1px solid #fecaca;
  color: #ef4444;
}

.op-delete:hover {
  background: #fef2f2;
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

:global(.mgmt-form-modal-wrap .ant-modal-footer) {
  border-top: none !important;
  padding: 10px 24px 20px 24px !important;
}
.sync-mode-hint {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--color-text-secondary, #999);
}

.broker-option-code {
  color: #94a3b8;
  font-size: 12px;
  margin-left: 4px;
}

.cash-balance-text {
  font-family: 'DIN Alternate', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
  font-size: 13px;
  font-weight: 600;
  color: #0f172a;
}
</style>
