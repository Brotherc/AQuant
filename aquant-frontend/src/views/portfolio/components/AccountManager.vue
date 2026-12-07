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

          <template v-else-if="column.dataIndex === 'status'">
            <div class="status-dot-wrap">
              <span class="status-dot dot-green"></span>
              <span class="status-text">正常</span>
            </div>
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
        <a-form-item label="券商机构" name="brokerPreset">
          <a-select
            v-model:value="selectedBrokerPreset"
            :disabled="Boolean(editingAccount)"
            placeholder="请选择券商或基金平台"
            show-search
            :filter-option="filterBrokerOption"
            @change="handleBrokerPresetChange"
          >
            <a-select-opt-group v-for="group in BROKER_GROUPS" :key="group.label" :label="group.label">
              <a-select-option
                v-for="item in group.options"
                :key="item.code"
                :value="item.code"
                :label="`${item.name} ${item.code}`"
              >
                {{ item.name }}
                <span v-if="item.code !== CUSTOM_BROKER_KEY" class="broker-option-code">({{ item.code }})</span>
              </a-select-option>
            </a-select-opt-group>
          </a-select>
        </a-form-item>
        <a-form-item v-if="isCustomBroker" label="自定义机构名称" name="brokerName">
          <a-input
            v-model:value="accountForm.brokerName"
            :disabled="Boolean(editingAccount)"
            placeholder="请输入券商或平台名称"
          />
        </a-form-item>
        <a-form-item :label="isCustomBroker ? '券商代码 (选填)' : '券商代码'" name="brokerCode">
          <a-input
            v-model:value="accountForm.brokerCode"
            :disabled="!isCustomBroker || Boolean(editingAccount)"
            :placeholder="isCustomBroker ? '选填，留空默认 OTHER' : '随券商机构自动填充'"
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
import { ref, reactive, computed } from 'vue';
import { message } from 'ant-design-vue';
import type { FormInstance, TableColumnType } from 'ant-design-vue';
import type {
  BrokerAccountVO,
  PortfolioCashVO,
  AccountType,
  BrokerAccountCreateRequest,
  BrokerAccountUpdateRequest
} from '@/types/portfolio';
import { ACCOUNT_TYPE_LABELS, SYNC_MODE_LABELS } from '@/types/portfolio';
import type { SyncMode } from '@/types/portfolio';
import {
  saveAccount,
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
  { title: '状态', dataIndex: 'status', key: 'status', width: 100, align: 'center' },
  { title: '操作', dataIndex: 'action', key: 'action', width: 210, align: 'center' }
];

interface BrokerPreset {
  code: string;
  aliases?: string[];
  name: string;
  defaultAccountType: AccountType;
  accountTypes: AccountType[];
  defaultSyncMode: SyncMode;
  syncModes: SyncMode[];
}

const CUSTOM_BROKER_KEY = '__CUSTOM__';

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

const SECURITIES_TYPES: AccountType[] = ['SECURITIES', 'MARGIN', 'FUND'];
const STANDARD_BROKER_SYNC: SyncMode[] = ['MANUAL', 'EASYTRADER'];

const CUSTOM_BROKER_PRESET: BrokerPreset = {
  code: CUSTOM_BROKER_KEY,
  name: '其他机构（自定义）',
  defaultAccountType: 'SECURITIES',
  accountTypes: ['SECURITIES', 'FUND', 'MARGIN', 'FUTURES'],
  defaultSyncMode: 'MANUAL',
  syncModes: STANDARD_BROKER_SYNC
};

const BROKER_GROUPS: { label: string; options: BrokerPreset[] }[] = [
  {
    label: '证券公司',
    options: [
      {
        code: 'EM',
        aliases: ['EASTMONEY'],
        name: '东方财富证券',
        defaultAccountType: 'SECURITIES',
        accountTypes: SECURITIES_TYPES,
        defaultSyncMode: 'EM_WEB',
        syncModes: ['EM_WEB', 'EASYTRADER', 'MANUAL']
      },
      {
        code: 'CMS',
        name: '招商证券',
        defaultAccountType: 'SECURITIES',
        accountTypes: SECURITIES_TYPES,
        defaultSyncMode: 'MANUAL',
        syncModes: STANDARD_BROKER_SYNC
      },
      {
        code: 'HTSC',
        name: '华泰证券',
        defaultAccountType: 'SECURITIES',
        accountTypes: SECURITIES_TYPES,
        defaultSyncMode: 'MANUAL',
        syncModes: STANDARD_BROKER_SYNC
      },
      {
        code: 'CITICS',
        name: '中信证券',
        defaultAccountType: 'SECURITIES',
        accountTypes: SECURITIES_TYPES,
        defaultSyncMode: 'MANUAL',
        syncModes: STANDARD_BROKER_SYNC
      },
      {
        code: 'GTJA',
        name: '国泰海通',
        defaultAccountType: 'SECURITIES',
        accountTypes: SECURITIES_TYPES,
        defaultSyncMode: 'MANUAL',
        syncModes: STANDARD_BROKER_SYNC
      },
      {
        code: 'GF',
        name: '广发证券',
        defaultAccountType: 'SECURITIES',
        accountTypes: SECURITIES_TYPES,
        defaultSyncMode: 'MANUAL',
        syncModes: STANDARD_BROKER_SYNC
      },
      {
        code: 'YINHE',
        name: '中国银河证券',
        defaultAccountType: 'SECURITIES',
        accountTypes: SECURITIES_TYPES,
        defaultSyncMode: 'MANUAL',
        syncModes: STANDARD_BROKER_SYNC
      },
      {
        code: 'PINGAN',
        name: '平安证券',
        defaultAccountType: 'SECURITIES',
        accountTypes: SECURITIES_TYPES,
        defaultSyncMode: 'MANUAL',
        syncModes: STANDARD_BROKER_SYNC
      },
      {
        code: 'GUOSEN',
        name: '国信证券',
        defaultAccountType: 'SECURITIES',
        accountTypes: SECURITIES_TYPES,
        defaultSyncMode: 'MANUAL',
        syncModes: STANDARD_BROKER_SYNC
      },
      {
        code: 'CSC',
        name: '中信建投',
        defaultAccountType: 'SECURITIES',
        accountTypes: SECURITIES_TYPES,
        defaultSyncMode: 'MANUAL',
        syncModes: STANDARD_BROKER_SYNC
      }
    ]
  },
  {
    label: '场外基金平台',
    options: [
      {
        code: 'TIANTIAN',
        name: '天天基金',
        defaultAccountType: 'FUND',
        accountTypes: ['FUND'],
        defaultSyncMode: 'MANUAL',
        syncModes: ['MANUAL']
      },
      {
        code: 'ALIPAY',
        name: '支付宝基金',
        defaultAccountType: 'FUND',
        accountTypes: ['FUND'],
        defaultSyncMode: 'MANUAL',
        syncModes: ['MANUAL']
      }
    ]
  },
  {
    label: '其他',
    options: [CUSTOM_BROKER_PRESET]
  }
];

const BROKER_PRESETS: BrokerPreset[] = BROKER_GROUPS.flatMap(g => g.options);

const findPresetByCode = (code?: string): BrokerPreset | undefined => {
  if (!code) return undefined;
  const upper = code.trim().toUpperCase();
  return BROKER_PRESETS.find(
    p => p.code !== CUSTOM_BROKER_KEY && (p.code === upper || p.aliases?.includes(upper))
  );
};

const findPresetByName = (name?: string): BrokerPreset | undefined => {
  if (!name) return undefined;
  const trimmed = name.trim();
  return BROKER_PRESETS.find(
    p => p.code !== CUSTOM_BROKER_KEY && (p.name === trimmed || trimmed.includes(p.name.replace(/证券$/, '')))
  );
};

// 账户表单
const accountModalVisible = ref(false);
const accountSubmitting = ref(false);
const editingAccount = ref<BrokerAccountVO | null>(null);
const accountFormRef = ref<FormInstance>();
const selectedBrokerPreset = ref<string>('EM');
const accountForm = reactive<BrokerAccountCreateRequest & BrokerAccountUpdateRequest>({
  portfolioId: 0,
  accountName: '',
  brokerName: '',
  accountType: 'SECURITIES',
  brokerCode: '',
  syncMode: 'MANUAL'
});

const currentPreset = computed<BrokerPreset>(
  () => BROKER_PRESETS.find(p => p.code === selectedBrokerPreset.value) ?? CUSTOM_BROKER_PRESET
);

const isCustomBroker = computed(() => selectedBrokerPreset.value === CUSTOM_BROKER_KEY);

const availableAccountTypes = computed(() => {
  const allowed = new Set(currentPreset.value.accountTypes);
  if (accountForm.accountType) allowed.add(accountForm.accountType as AccountType);
  return ALL_ACCOUNT_TYPE_OPTIONS.filter(opt => allowed.has(opt.value));
});

const availableSyncModes = computed(() => {
  const allowed = new Set(currentPreset.value.syncModes);
  if (accountForm.syncMode) allowed.add(accountForm.syncMode as SyncMode);
  return ALL_SYNC_MODE_OPTIONS.filter(opt => allowed.has(opt.value));
});

const accountRules = computed(() => ({
  brokerName: isCustomBroker.value
    ? [{ required: true, message: '请输入券商或平台名称', trigger: 'blur' }]
    : []
}));

const buildDefaultAccountName = (
  brokerName: string,
  accountType: AccountType,
  excludeId?: number
): string => {
  const baseName =
    accountType === 'MARGIN'
      ? `${brokerName}（两融）`
      : accountType === 'FUTURES'
        ? `${brokerName}（期货）`
        : brokerName;
  const existingNames = new Set(
    props.accounts
      .filter(acc => acc.id !== excludeId)
      .map(acc => acc.accountName?.trim())
      .filter(Boolean)
  );
  if (!existingNames.has(baseName)) {
    return baseName;
  }
  let index = 2;
  while (existingNames.has(`${baseName} ${index}`)) {
    index++;
  }
  return `${baseName} ${index}`;
};

const filterBrokerOption = (input: string, option?: { label?: string; value?: string }) => {
  const keyword = input.trim().toLowerCase();
  if (!keyword) return true;
  return (
    String(option?.label || '').toLowerCase().includes(keyword) ||
    String(option?.value || '').toLowerCase().includes(keyword)
  );
};

const handleBrokerPresetChange = (code: string) => {
  const preset = BROKER_PRESETS.find(p => p.code === code);
  if (!preset) return;
  if (code === CUSTOM_BROKER_KEY) {
    accountForm.brokerName = '';
    accountForm.brokerCode = '';
    accountForm.accountType = preset.defaultAccountType;
    accountForm.syncMode = preset.defaultSyncMode;
    return;
  }
  accountForm.brokerName = preset.name;
  accountForm.brokerCode = preset.code;
  accountForm.accountType = preset.defaultAccountType;
  accountForm.syncMode = preset.defaultSyncMode;
};

const openAccountModal = (acc?: BrokerAccountVO) => {
  editingAccount.value = acc || null;
  if (acc) {
    accountForm.portfolioId = acc.portfolioId;
    accountForm.accountName = acc.accountName;
    const matched = findPresetByCode(acc.brokerCode) || findPresetByName(acc.brokerName);
    if (matched) {
      selectedBrokerPreset.value = matched.code;
      accountForm.brokerName = matched.name;
      accountForm.brokerCode = matched.code;
    } else {
      selectedBrokerPreset.value = CUSTOM_BROKER_KEY;
      accountForm.brokerName = acc.brokerName || '';
      accountForm.brokerCode = acc.brokerCode || '';
    }
    accountForm.accountType = acc.accountType || 'SECURITIES';
    accountForm.syncMode = acc.syncMode || 'MANUAL';
  } else {
    accountForm.portfolioId = props.currentPortfolioId || 0;
    accountForm.accountName = '';
    selectedBrokerPreset.value = 'EM';
    handleBrokerPresetChange('EM');
  }
  accountModalVisible.value = true;
  accountFormRef.value?.clearValidate();
};

const handleSaveAccount = async () => {
  try {
    await accountFormRef.value?.validate();
    accountSubmitting.value = true;
    const resolvedBrokerCode = isCustomBroker.value
      ? (accountForm.brokerCode?.trim().toUpperCase() || 'OTHER')
      : currentPreset.value.code;
    const resolvedBrokerName = isCustomBroker.value
      ? (accountForm.brokerName?.trim() || '自定义机构')
      : currentPreset.value.name;
    const editing = editingAccount.value;
    const brokerOrTypeChanged =
      !editing ||
      editing.brokerName !== resolvedBrokerName ||
      editing.accountType !== accountForm.accountType ||
      !editing.accountName?.trim();
    const resolvedAccountName = brokerOrTypeChanged
      ? buildDefaultAccountName(resolvedBrokerName, accountForm.accountType as AccountType, editing?.id)
      : editing.accountName.trim();
    await saveAccount({
      id: editing?.id,
      portfolioId: props.currentPortfolioId || 1,
      accountName: resolvedAccountName,
      brokerName: resolvedBrokerName,
      accountType: accountForm.accountType,
      brokerCode: resolvedBrokerCode,
      syncMode: accountForm.syncMode
    });
    message.success(editingAccount.value ? '账户修改成功' : '券商账户创建成功');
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
  return findPresetByName(name)?.code || 'OTHER';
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

.status-dot-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
}

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}

.dot-green {
  background: #10b981;
}

.status-text {
  font-size: 12px;
  color: #1e293b;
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
