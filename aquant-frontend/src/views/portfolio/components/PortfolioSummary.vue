<template>
  <div class="portfolio-summary-cards">
    <div class="summary-grid">
      <!-- 1. 总资产 -->
      <a-card hoverable class="summary-metric-card" :body-style="{ padding: '14px 12px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
        <div class="card-label">总资产 ({{ summary?.baseCurrency || 'CNY' }})</div>
        <div class="card-value main-value">
          <a-spin :spinning="loading" size="small">
            {{ formatMoney(summary?.totalAsset) }}
          </a-spin>
        </div>
        <div class="card-sub-info">
          <span>市值 + 现金</span>
        </div>
      </a-card>

      <!-- 2. 证券总市值 -->
      <a-card hoverable class="summary-metric-card" :body-style="{ padding: '14px 12px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
        <div class="card-label">证券总市值</div>
        <div class="card-value">
          <a-spin :spinning="loading" size="small">
            {{ formatMoney(summary?.marketValue) }}
          </a-spin>
        </div>
        <div class="card-sub-info">
          <span>占比 {{ calcAssetRatio(summary?.marketValue, summary?.totalAsset) }}</span>
        </div>
      </a-card>

      <!-- 3. 持仓成本 -->
      <a-card hoverable class="summary-metric-card" :body-style="{ padding: '14px 12px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
        <div class="card-label">持仓成本</div>
        <div class="card-value">
          <a-spin :spinning="loading" size="small">
            {{ formatMoney(summary?.costAmount) }}
          </a-spin>
        </div>
        <div class="card-sub-info">
          <span>持仓标的 {{ summary?.positionCount ?? (summary?.positions?.length || 0) }} 只</span>
        </div>
      </a-card>

      <!-- 4. 持仓浮动盈亏 -->
      <a-card hoverable class="summary-metric-card" :body-style="{ padding: '14px 12px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
        <div class="card-label">持仓浮动盈亏</div>
        <div class="card-value" :class="getProfitClass(summary?.unrealizedProfit)">
          <a-spin :spinning="loading" size="small">
            {{ formatSignedMoney(summary?.unrealizedProfit) }}
          </a-spin>
        </div>
        <div class="card-sub-info">
          <span>收益率 <span :class="getProfitClass(summary?.unrealizedProfitRate)">{{ formatSignedRate(summary?.unrealizedProfitRate) }}</span></span>
        </div>
      </a-card>

      <!-- 5. 当日盈亏 -->
      <a-card hoverable class="summary-metric-card" :body-style="{ padding: '14px 12px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
        <div class="card-label">当日盈亏</div>
        <div class="card-value" :class="getProfitClass(summary?.dayIncome)">
          <a-spin :spinning="loading" size="small">
            {{ formatOptionalSignedMoney(summary?.dayIncome) }}
          </a-spin>
        </div>
        <div class="card-sub-info">
          <span v-if="summary?.dayIncomeRate !== null && summary?.dayIncomeRate !== undefined">
            当日比例 <span :class="getProfitClass(summary?.dayIncomeRate)">{{ formatSignedRate(summary?.dayIncomeRate) }}</span>
          </span>
          <span v-else>今日盈亏变动</span>
        </div>
      </a-card>

      <!-- 6. 可用资金 -->
      <a-card hoverable class="summary-metric-card" :body-style="{ padding: '14px 12px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
        <div class="card-label">可用资金</div>
        <div class="card-value">
          <a-spin :spinning="loading" size="small">
            {{ formatMoney(summary?.availableCash) }}
          </a-spin>
        </div>
        <div class="card-sub-info">
          <span>可用于买入</span>
        </div>
      </a-card>

      <!-- 7. 可取资金 -->
      <a-card hoverable class="summary-metric-card" :body-style="{ padding: '14px 12px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
        <div class="card-label">可取资金</div>
        <div class="card-value">
          <a-spin :spinning="loading" size="small">
            {{ formatMoney(summary?.withdrawableCash) }}
          </a-spin>
        </div>
        <div class="card-sub-info">
          <span>可转出银行卡</span>
        </div>
      </a-card>

      <!-- 8. 冻结资金 -->
      <a-card hoverable class="summary-metric-card" :body-style="{ padding: '14px 12px', flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }">
        <div class="card-label">冻结资金</div>
        <div class="card-value">
          <a-spin :spinning="loading" size="small">
            {{ formatMoney(summary?.frozenCash) }}
          </a-spin>
        </div>
        <div class="card-sub-info">
          <span>挂单 / 在途冻结</span>
        </div>
      </a-card>
    </div>
  </div>
</template>

<script lang="ts" setup>
import type { PortfolioSummaryVO } from '@/types/portfolio';

defineProps<{
  summary: PortfolioSummaryVO | null;
  loading: boolean;
}>();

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

const formatOptionalSignedMoney = (val?: number | null): string => {
  if (val === undefined || val === null || isNaN(val)) return '--';
  const prefix = val > 0 ? '+' : '';
  return prefix + formatMoney(val);
};

const formatSignedRate = (val?: number | null): string => {
  if (val === undefined || val === null || isNaN(val)) return '0.00%';
  const prefix = val > 0 ? '+' : '';
  return prefix + Number(val).toFixed(2) + '%';
};

const getProfitClass = (val?: number | null): string => {
  if (!val || isNaN(val) || val === 0) return 'text-flat';
  return val > 0 ? 'text-up' : 'text-down';
};

const calcAssetRatio = (part?: number | null, total?: number | null): string => {
  if (!part || !total || total <= 0) return '0.00%';
  return ((part / total) * 100).toFixed(2) + '%';
};
</script>

<style scoped>
.portfolio-summary-cards {
  margin-bottom: 16px;
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(8, minmax(0, 1fr));
  gap: 10px;
}

.summary-metric-card {
  min-height: 94px;
  display: flex;
  flex-direction: column;
}

.card-label {
  font-size: 12px;
  color: #64748b;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.card-value {
  font-family: 'DIN Alternate', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
  font-size: clamp(15px, 1.25vw, 20px);
  font-weight: 700;
  color: #0f172a;
  line-height: 1.25;
  margin: 4px 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.main-value {
  font-size: clamp(16px, 1.35vw, 22px);
}

.text-up {
  color: #10b981 !important;
}

.text-down {
  color: #ef4444 !important;
}

.text-flat {
  color: #64748b !important;
}

.card-sub-info {
  font-size: 11px;
  color: #94a3b8;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

@media (max-width: 1280px) {
  .summary-grid {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .summary-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
