<template>
  <a-modal
    :visible="visible"
    :title="modalTitle"
    :footer="null"
    width="min(1240px, 92vw)"
    :body-style="{ maxHeight: '85vh', overflowY: 'auto' }"
    centered
    destroy-on-close
    @cancel="emit('update:visible', false)"
  >
    <div v-if="batch?.errorMessage" class="batch-error-banner">
      {{ batch.errorMessage }}
    </div>

    <a-table
      :columns="columns"
      :data-source="trades"
      :loading="loading"
      :pagination="pagination"
      row-key="id"
      size="small"
      :scroll="{ x: 'max-content' }"
      @change="handleTableChange"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.dataIndex === 'tradeTime'">
          {{ formatTime(record.tradeTime) }}
        </template>

        <template v-else-if="column.dataIndex === 'tradeType'">
          <a-tag :color="tradeTypeColor(record.tradeType)">
            {{ TRADE_TYPE_LABELS[record.tradeType as TradeType] || record.tradeType }}
          </a-tag>
        </template>

        <template v-else-if="column.dataIndex === 'symbol'">
          <div v-if="record.symbol || record.assetCode" class="symbol-cell">
            <span class="symbol-code">{{ record.symbol || record.assetCode }}</span>
            <span v-if="record.stockName || record.assetName" class="symbol-name">
              {{ record.stockName || record.assetName }}
            </span>
          </div>
          <span v-else class="text-muted">-</span>
        </template>

        <template v-else-if="column.dataIndex === 'price'">
          {{ formatNumber(record.price, 4) }}
        </template>

        <template v-else-if="column.dataIndex === 'quantity'">
          {{ formatNumber(record.quantity, 4) }}
        </template>

        <template v-else-if="column.dataIndex === 'amount'">
          {{ formatAmount(record.netAmount ?? record.grossAmount ?? record.amount) }}
        </template>

        <template v-else-if="column.dataIndex === 'totalFee'">
          {{ formatAmount(calcTotalFee(record)) }}
        </template>

        <template v-else-if="column.dataIndex === 'status'">
          <a-tag :color="record.status === 'REVERSED' ? 'default' : 'green'">
            {{ record.status === 'REVERSED' ? '已冲正' : '正常' }}
          </a-tag>
        </template>
      </template>
    </a-table>
  </a-modal>
</template>

<script lang="ts" setup>
import { computed, ref, watch } from 'vue';
import type { TableColumnType } from 'ant-design-vue';
import { message } from 'ant-design-vue';
import { getTradePage } from '@/api/portfolio';
import type {
  PortfolioImportBatchVO,
  PortfolioTradeVO,
  TradeType
} from '@/types/portfolio';
import { TRADE_TYPE_LABELS } from '@/types/portfolio';

const props = defineProps<{
  visible: boolean;
  batch: PortfolioImportBatchVO | null;
}>();

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void;
}>();

const loading = ref(false);
const trades = ref<PortfolioTradeVO[]>([]);
const total = ref(0);
const current = ref(1);
const pageSize = ref(10);

const modalTitle = computed(() => {
  if (!props.batch) return '导入批次明细';
  const name = props.batch.fileName || props.batch.sourceFileName || `批次 #${props.batch.id}`;
  return `导入批次明细 - ${name}`;
});

const pagination = computed(() => ({
  current: current.value,
  pageSize: pageSize.value,
  total: total.value,
  showSizeChanger: true,
  pageSizeOptions: ['10', '20', '50'],
  showTotal: (count: number) => `共 ${count} 笔`
}));

const columns: TableColumnType<PortfolioTradeVO>[] = [
  { title: '交易时间', dataIndex: 'tradeTime', key: 'tradeTime', width: 150 },
  { title: '交易类型', dataIndex: 'tradeType', key: 'tradeType', width: 90, align: 'center' },
  { title: '标的信息', dataIndex: 'symbol', key: 'symbol', width: 140 },
  { title: '成交价格', dataIndex: 'price', key: 'price', align: 'right', width: 95 },
  { title: '数量', dataIndex: 'quantity', key: 'quantity', align: 'right', width: 90 },
  { title: '发生金额', dataIndex: 'amount', key: 'amount', align: 'right', width: 110 },
  { title: '总费用', dataIndex: 'totalFee', key: 'totalFee', align: 'right', width: 85 },
  { title: '状态', dataIndex: 'status', key: 'status', align: 'center', width: 75 },
  { title: '备注', dataIndex: 'remark', key: 'remark', width: 160, ellipsis: true }
];

const loadBatchTrades = async () => {
  if (!props.batch?.id) {
    trades.value = [];
    total.value = 0;
    return;
  }
  loading.value = true;
  try {
    const res = await getTradePage(undefined, {
      accountId: props.batch.accountId,
      importBatchId: props.batch.id,
      page: current.value - 1,
      size: pageSize.value
    });
    trades.value = res.content || [];
    total.value = res.totalElements || 0;
  } catch (err: any) {
    message.error(err?.message || '加载导入批次明细失败');
  } finally {
    loading.value = false;
  }
};

watch(
  () => [props.visible, props.batch?.id] as const,
  ([visible, batchId]) => {
    if (visible && batchId) {
      current.value = 1;
      loadBatchTrades();
    } else if (!visible) {
      trades.value = [];
      total.value = 0;
    }
  },
  { immediate: true }
);

const handleTableChange = (pag: any) => {
  current.value = pag.current || 1;
  pageSize.value = pag.pageSize || 10;
  loadBatchTrades();
};

const formatTime = (val?: string) => (val ? val.replace('T', ' ').slice(0, 19) : '-');

const formatNumber = (val?: number | null, maxDecimals = 4) => {
  if (val === null || val === undefined) return '-';
  return Number(val).toLocaleString('zh-CN', { maximumFractionDigits: maxDecimals });
};

const formatAmount = (val?: number | null) => {
  if (val === null || val === undefined) return '-';
  return Number(val).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
};

const calcTotalFee = (record: PortfolioTradeVO) => {
  if (record.totalFee !== null && record.totalFee !== undefined) return record.totalFee;
  return (record.commission || 0) + (record.stampDuty || 0) + (record.transferFee || 0) + (record.otherFee || 0);
};

const tradeTypeColor = (type?: string) => {
  if (type === 'BUY' || type === 'SUBSCRIBE' || type === 'TRANSFER_IN' || type === 'CASH_DEPOSIT') {
    return 'blue';
  }
  if (type === 'SELL' || type === 'REDEEM' || type === 'TRANSFER_OUT' || type === 'CASH_WITHDRAW') {
    return 'orange';
  }
  return 'default';
};
</script>

<style scoped>
.batch-error-banner {
  padding: 8px 12px;
  margin-bottom: 12px;
  font-size: 13px;
  color: #b91c1c;
  background: #fef2f2;
  border: 1px solid #fecaca;
  border-radius: 6px;
}

.symbol-cell {
  display: flex;
  flex-direction: column;
}

.symbol-code {
  font-weight: 600;
  color: #0f172a;
}

.symbol-name {
  font-size: 12px;
  color: #64748b;
}

.text-muted {
  color: #94a3b8;
}
</style>
