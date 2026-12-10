<template>
  <div class="trade-summary-cards">
    <a-row :gutter="[14, 14]">
      <!-- 1. 交易笔数 -->
      <a-col :xs="24" :sm="12" :md="8" :lg="5">
        <a-card hoverable class="trade-metric-card" :body-style="{ padding: '16px 18px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
          <div class="card-label">交易笔数</div>
          <div class="card-value">
            <span class="num-text">{{ totalCount }}</span>
            <span class="unit-text">笔</span>
          </div>
          <div class="card-sub-info">近 3 个月</div>
        </a-card>
      </a-col>

      <!-- 2. 累计买入金额 -->
      <a-col :xs="24" :sm="12" :md="8" :lg="5">
        <a-card hoverable class="trade-metric-card" :body-style="{ padding: '16px 18px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
          <div class="card-label">累计买入金额</div>
          <div class="card-value">
            <span class="num-text">{{ formatMoney(buyAmount) }}</span>
            <span class="currency-text">CNY</span>
          </div>
          <div class="card-sub-info">总计 {{ buyCount }} 笔</div>
        </a-card>
      </a-col>

      <!-- 3. 累计卖出金额 -->
      <a-col :xs="24" :sm="12" :md="8" :lg="5">
        <a-card hoverable class="trade-metric-card" :body-style="{ padding: '16px 18px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
          <div class="card-label">累计卖出金额</div>
          <div class="card-value">
            <span class="num-text">{{ formatMoney(sellAmount) }}</span>
            <span class="currency-text">CNY</span>
          </div>
          <div class="card-sub-info">总计 {{ sellCount }} 笔</div>
        </a-card>
      </a-col>

      <!-- 4. 分红与税费 -->
      <a-col :xs="24" :sm="12" :md="8" :lg="4">
        <a-card hoverable class="trade-metric-card" :body-style="{ padding: '16px 18px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
          <div class="card-label">分红与税费</div>
          <div class="card-value" :class="dividendTaxClass">
            <span class="num-text">{{ formatSignedMoney(netDividendTax) }}</span>
            <span class="currency-text">CNY</span>
          </div>
          <div class="card-sub-info">
            分红 {{ formatMoney(dividendAmount) }} / 税费 {{ formatMoney(taxAmount) }}
          </div>
        </a-card>
      </a-col>

      <!-- 5. 最近导入 / 同步 -->
      <a-col :xs="24" :sm="12" :md="8" :lg="5">
        <a-card hoverable class="trade-metric-card" :body-style="{ padding: '16px 18px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
          <div class="card-label">最近导入 / 同步</div>
          <div class="card-value time-val">
            {{ latestImportTime }}
          </div>
          <div class="card-sub-info">{{ latestSourceLabel }}</div>
        </a-card>
      </a-col>
    </a-row>
  </div>
</template>

<script lang="ts" setup>
import { computed } from 'vue';
import type { PortfolioTradeVO } from '@/types/portfolio';

const props = defineProps<{
  trades: PortfolioTradeVO[];
  totalTradesCount?: number;
  lastImportTime?: string;
  lastImportSource?: string;
}>();

const latestSourceLabel = computed(() => {
  const source = (props.lastImportSource || '').toUpperCase();
  if (!source) return '暂无导入或同步记录';
  if (source === 'EM_WEB') return '来自东财网页同步';
  if (source === 'EASYTRADER') return '来自客户端同步';
  if (source === 'MANUAL') return '来自手动录入';
  if (source === 'API' || source === 'SYSTEM') return '来自系统自动同步';
  return '来自文件导入';
});

const formatMoney = (val?: number | null): string => {
  if (val === undefined || val === null || isNaN(val)) return '0.00';
  return Number(val).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  });
};

const formatSignedMoney = (val?: number | null): string => {
  if (val === undefined || val === null || isNaN(val)) return '0.00';
  const prefix = val > 0 ? '+' : '';
  return prefix + formatMoney(val);
};

const totalCount = computed(() => {
  return props.totalTradesCount ?? (props.trades ? props.trades.length : 0);
});

const buyTrades = computed(() => {
  return (props.trades || []).filter((t) => t.tradeType === 'BUY' || t.tradeType === 'SUBSCRIBE');
});

const buyAmount = computed(() => {
  return buyTrades.value.reduce((acc, cur) => acc + (Number(cur.amount ?? cur.grossAmount) || 0), 0);
});

const buyCount = computed(() => {
  return buyTrades.value.length;
});

const sellTrades = computed(() => {
  return (props.trades || []).filter((t) => t.tradeType === 'SELL' || t.tradeType === 'REDEEM');
});

const sellAmount = computed(() => {
  return sellTrades.value.reduce((acc, cur) => acc + (Number(cur.amount ?? cur.grossAmount) || 0), 0);
});

const sellCount = computed(() => {
  return sellTrades.value.length;
});

const dividendAmount = computed(() => {
  return (props.trades || [])
    .filter((t) => t.tradeType === 'DIVIDEND_CASH' || t.tradeType === 'DIVIDEND_SHARE')
    .reduce((acc, cur) => acc + (Number(cur.amount ?? cur.grossAmount) || 0), 0);
});

const taxAmount = computed(() => {
  return (props.trades || [])
    .filter((t) => t.tradeType === 'TAX' || t.tradeType === 'FEE')
    .reduce((acc, cur) => acc + (Number(cur.amount ?? cur.taxFee ?? cur.totalFee) || 0), 0);
});

const netDividendTax = computed(() => {
  return dividendAmount.value - taxAmount.value;
});

const dividendTaxClass = computed(() => {
  if (netDividendTax.value > 0) return 'text-up';
  if (netDividendTax.value < 0) return 'text-down';
  return '';
});

const latestImportTime = computed(() => {
  return props.lastImportTime || '-';
});
</script>

<style scoped>
.trade-summary-cards {
  margin-bottom: 16px;
}

.trade-metric-card {
  min-height: 104px;
  display: flex;
  flex-direction: column;
}

.card-label {
  font-size: 13px;
  color: #64748b;
  font-weight: 500;
}

.card-value {
  font-family: 'DIN Alternate', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
  font-size: 22px;
  font-weight: 700;
  color: #0f172a;
  line-height: 1.2;
  margin: 4px 0;
  display: flex;
  align-items: baseline;
  gap: 4px;
}

.time-val {
  font-size: 16px;
  font-weight: 600;
}

.currency-text,
.unit-text {
  font-size: 12px;
  font-weight: normal;
  color: #64748b;
}

.text-up {
  color: #10b981 !important;
}

.text-down {
  color: #10b981 !important; /* Note: in trade table overview tax/dividend, green or cyan */
}

.card-sub-info {
  font-size: 12px;
  color: #94a3b8;
}
</style>
