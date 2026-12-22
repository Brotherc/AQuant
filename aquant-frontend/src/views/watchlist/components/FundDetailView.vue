<template>
  <div class="fund-detail-view">
    <!-- Header: Fund Meta Summary -->
    <div class="detail-header">
      <div class="fund-main-info">
        <h2 class="fund-title">
          <span class="fund-title-text" :title="stock.stockName">{{ stock.stockName }}</span>
          <a-tag :bordered="false" class="fund-code-tag">{{ stock.stockCode }}</a-tag>
          <a-tag v-if="stock.fundType" color="blue" :bordered="false">{{ stock.fundType }}</a-tag>
        </h2>
      </div>

      <div class="header-metrics">
        <div class="price-row" :class="getPriceColor(stock.changePercent)">
          <span class="latest-price">{{ (stock.unitNetValue ?? stock.latestPrice) != null ? (stock.unitNetValue ?? stock.latestPrice)!.toFixed(4) : '-' }}</span>
          <span class="price-change">{{ stock.changePercent != null && stock.changePercent > 0 ? '+' : '' }}{{ stock.changePercent != null ? stock.changePercent.toFixed(2) + '%' : '-' }}</span>
        </div>
        <a-divider type="vertical" class="header-metric-divider" />
        <div class="nav-date-meta">
          <span class="label">净值日期</span>
          <span class="value">{{ stock.netValueDate || '-' }}</span>
        </div>
      </div>
    </div>

    <a-divider style="margin: 12px 0 16px 0" />

    <div class="detail-body">
      <!-- Left: Expanded Fund Net Value Chart -->
      <div class="chart-section">
        <FundNetValueChart :fundCode="stock.stockCode" :showMA="true" class="fund-chart-item" />
      </div>

      <!-- Right: Latest Holdings Table -->
      <div class="info-sidebar">
        <div class="sidebar-section">
          <div class="section-title">
            <span v-if="holdingList[0]?.reportYear && holdingList[0]?.reportQuarter" class="holding-sub">
              ({{ holdingList[0].reportYear }}Q{{ holdingList[0].reportQuarter }})
            </span>
            重仓股票
          </div>
          <a-table
            :columns="holdingColumns"
            :data-source="holdingList"
            :loading="holdingLoading"
            :pagination="false"
            row-key="id"
            size="middle"
            class="table-flex-fill"
            :scroll="{ y: 390 }"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'stock'">
                <div class="table-stock-cell">
                  <span class="table-stock-cell__name">{{ record.stockName || '-' }}</span>
                  <span class="table-stock-cell__code">{{ record.stockCode || '' }}</span>
                </div>
              </template>
            </template>
          </a-table>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, watch } from 'vue';
import type { WatchlistStockVO } from '@/api/watchlist';
import { getLatestFundHoldings, type StockFundPortfolioHoldingVO } from '@/api/fund';
import FundNetValueChart from '../../fund/components/FundNetValueChart.vue';

const props = defineProps<{
  stock: WatchlistStockVO;
}>();

const holdingList = ref<StockFundPortfolioHoldingVO[]>([]);
const holdingLoading = ref(false);

const holdingColumns = [
  { title: '股票', dataIndex: 'stockName', key: 'stock', width: 130 },
  { 
    title: '占净值(%)', 
    dataIndex: 'netValueRatio', 
    width: 90, 
    align: 'right', 
    customRender: ({ text }: any) => text != null ? text.toFixed(2) + '%' : '-' 
  },
  { 
    title: '持股数(万股)', 
    dataIndex: 'holdShares', 
    width: 100, 
    align: 'right', 
    customRender: ({ text }: any) => text != null ? (text / 10000).toFixed(2) : '-' 
  },
  { 
    title: '市值(万元)', 
    dataIndex: 'marketValue', 
    width: 100, 
    align: 'right', 
    customRender: ({ text }: any) => text != null ? (text / 10000).toFixed(2) : '-' 
  }
];

const getPriceColor = (val?: number) => {
  if (val === undefined || val === null || val === 0) return 'neutral';
  return val > 0 ? 'up' : 'down';
};

const fetchHoldings = async () => {
  if (!props.stock?.stockCode) return;
  holdingLoading.value = true;
  try {
    const res = await getLatestFundHoldings(props.stock.stockCode);
    holdingList.value = res.data?.data || [];
  } catch (err) {
    console.error('获取基金持仓列表失败:', err);
  } finally {
    holdingLoading.value = false;
  }
};

watch(() => props.stock?.stockCode, () => {
  fetchHoldings();
}, { immediate: true });

onMounted(() => {
  fetchHoldings();
});
</script>

<style scoped>
.fund-detail-view {
  display: flex;
  flex-direction: column;
  color: var(--color-text-primary);
}

.detail-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}

.fund-main-info {
  min-width: 0;
}

.fund-title {
  font-size: 18px;
  font-weight: 700;
  margin: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.fund-code-tag {
  font-family: var(--font-family-num);
  font-variant-numeric: tabular-nums;
  font-weight: 500;
  margin-inline-end: 0;
}

.header-metrics {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-shrink: 0;
}

.price-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.price-row.up { color: var(--color-up, #ef4444); }
.price-row.down { color: var(--color-down, #10b981); }
.price-row.neutral { color: var(--color-text-secondary); }

.latest-price {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.2;
  font-family: var(--font-family-num);
  font-variant-numeric: tabular-nums;
}

.price-change {
  font-size: 14px;
  font-weight: 600;
  font-family: var(--font-family-num);
  font-variant-numeric: tabular-nums;
}

.header-metric-divider {
  margin: 0;
  height: 14px;
  align-self: center;
}

.nav-date-meta {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
  font-size: 12px;
  color: var(--color-text-tertiary);
}

.nav-date-meta .value {
  font-family: var(--font-family-num);
  font-variant-numeric: tabular-nums;
}

.detail-body {
  display: flex;
  gap: 16px;
  height: 480px;
  min-height: 400px;
}

.chart-section {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  min-width: 0;
}

.fund-chart-item {
  flex: 1;
  width: 100%;
  min-height: 320px;
}

.section-title {
  font-size: 16px;
  font-weight: 600;
  text-align: right;
  margin-bottom: 8px;
}

.holding-sub {
  font-size: 12px;
  font-weight: normal;
  color: var(--color-text-tertiary);
  margin-right: 6px;
}

.info-sidebar {
  width: 540px;
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
}

.sidebar-section {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
}

</style>
