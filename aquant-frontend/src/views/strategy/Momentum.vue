<template>
  <div class="momentum-container">
    <!-- 顶部独立模式切换与操作栏 -->
    <div class="strategy-mode-bar">
      <div class="strategy-mode-bar__left">
        <div class="strategy-mode-tabs">
          <button
            class="strategy-mode-tab-btn"
            :class="{ active: analysisMode === 'signal' }"
            @click="setAnalysisMode('signal')"
          >
            实时信号
          </button>
          <button
            class="strategy-mode-tab-btn"
            :class="{ active: analysisMode === 'backtest' }"
            @click="setAnalysisMode('backtest')"
          >
            历史回测
          </button>
        </div>
      </div>

      <div class="strategy-mode-bar__right">
        <span v-if="analysisMode === 'backtest' && backtestLastTime" class="refresh-time-text">
          更新于 {{ formatDateTime(backtestLastTime) }}
        </span>

        <span v-if="analysisMode === 'backtest' && backtestLastTime" class="strategy-meta-divider" />

        <a-button type="link" class="strategy-help-link" @click="infoVisible = true">
          <info-circle-outlined /> 了解动量策略
        </a-button>
      </div>
    </div>

    <!-- 主表格卡片（整合搜索过滤工具栏与数据表格） -->
    <div class="table-card">
      <!-- 搜索过滤工具栏 -->
      <div class="table-toolbar">
        <div ref="searchFormWrapperRef">
          <a-form
            class="strategy-search-form strategy-search-form--signal"
            layout="inline"
            :model="queryParams"
            @finish="handleSearch"
          >
            <a-form-item label="所属市场">
              <a-select v-model:value="queryParams.market" style="width: 120px">
                <a-select-option value="sh">沪市 (SH)</a-select-option>
                <a-select-option value="sz">深市 (SZ)</a-select-option>
                <a-select-option value="bj">北交所 (BJ)</a-select-option>
              </a-select>
            </a-form-item>
            <a-form-item label="股票代码">
              <a-input v-model:value="queryParams.code" placeholder="输入代码" allow-clear style="width: 120px" />
            </a-form-item>
            <a-form-item label="回望天数">
              <a-select v-model:value="queryParams.lookbackDays" style="width: 85px">
                <a-select-option :value="10">10天</a-select-option>
                <a-select-option :value="20">20天</a-select-option>
                <a-select-option :value="60">60天</a-select-option>
                <a-select-option :value="120">120天</a-select-option>
              </a-select>
            </a-form-item>
            <a-form-item label="信号阈值(%)" v-if="analysisMode === 'signal'">
              <a-select v-model:value="queryParams.threshold" style="width: 85px">
                <a-select-option :value="3">3%</a-select-option>
                <a-select-option :value="5">5%</a-select-option>
                <a-select-option :value="10">10%</a-select-option>
                <a-select-option :value="15">15%</a-select-option>
              </a-select>
            </a-form-item>
            <a-form-item label="交易信号" v-if="analysisMode === 'signal'">
              <a-select v-model:value="queryParams.signal" placeholder="请选择" allow-clear style="width: 95px">
                <a-select-option value="BUY">强势</a-select-option>
                <a-select-option value="SELL">弱势</a-select-option>
                <a-select-option value="HOLD">中性</a-select-option>
              </a-select>
            </a-form-item>
            <a-form-item label="回测年数" v-if="analysisMode === 'backtest'">
              <a-select v-model:value="queryParams.recentYears" style="width: 95px">
                <a-select-option :value="1">近 1 年</a-select-option>
                <a-select-option :value="2">近 2 年</a-select-option>
                <a-select-option :value="3">近 3 年</a-select-option>
                <a-select-option :value="5">近 5 年</a-select-option>
              </a-select>
            </a-form-item>
            <a-form-item label="可靠度" v-if="analysisMode === 'backtest'">
              <a-select v-model:value="queryParams.reliability" placeholder="全部" allow-clear style="width: 110px">
                <a-select-option v-for="option in reliabilityOptions" :key="option" :value="option">
                  {{ option }}
                </a-select-option>
              </a-select>
            </a-form-item>
            <a-form-item label="自选分组">
              <a-select
                v-model:value="queryParams.watchlistGroupId"
                placeholder="全部"
                allow-clear
                style="width: 125px"
                :disabled="!isLoggedIn"
                :loading="watchlistGroupsLoading"
              >
                <a-select-option v-for="group in watchlistGroups" :key="group.id" :value="group.id">
                  {{ group.name }}
                </a-select-option>
              </a-select>
            </a-form-item>
            <a-form-item
              class="strategy-search-form-submit"
              :class="{ 'strategy-search-form-submit--wrapped': analysisMode === 'backtest' && backtestSubmitWrapped }"
            >
              <a-button type="primary" html-type="submit">查询</a-button>
            </a-form-item>
          </a-form>
        </div>
      </div>

      <!-- 数据表格 -->
      <div class="table-body-wrap">
        <a-table
          :key="analysisMode"
          :columns="columns"
          :data-source="dataSource"
          :loading="loading"
          :pagination="pagination"
          :scroll="{ x: tableScrollX }"
          @change="handleTableChange"
          row-key="id"
          size="middle"
          class="strategy-main-table"
        >
          <template #bodyCell="{ column, text, record }">
            <template v-if="column.key === 'code'">
              <a-tag :bordered="false" class="stock-code-tag">{{ text }}</a-tag>
            </template>
            <template v-if="column.key === 'signal'">
              <a-tag :bordered="false" :class="['signal-tag', getSignalLabel(text).class]">
                {{ getSignalLabel(text).text }}
              </a-tag>
            </template>
            <template v-if="column.key === 'momentumValue'">
              <span :style="{ color: text > 0 ? '#EF4444' : (text < 0 ? '#10B981' : 'inherit') }">
                {{ text != null ? (text > 0 ? '+' : '') + text.toFixed(2) + '%' : '-' }}
              </span>
            </template>
            <template v-if="column.key === 'totalReturn'">
              <span :style="{ color: text > 0 ? '#EF4444' : (text < 0 ? '#10B981' : 'inherit') }">
                {{ text > 0 ? '+' : '' }}{{ text != null ? (text * 100).toFixed(2) + '%' : '-' }}
              </span>
            </template>
            <template v-if="column.key === 'winRate'">
              <span>{{ text != null ? (text * 100).toFixed(1) + '%' : '-' }}</span>
            </template>
            <template v-if="column.key === 'pValue'">
              <span :style="{ color: text != null && text < 0.05 ? '#EF4444' : 'inherit' }">
                {{ text != null ? text.toFixed(4) : '-' }}
              </span>
            </template>
            <template v-if="column.key === 'reliability'">
              <a-tag
                v-if="text"
                :bordered="false"
                class="reliability-tag"
                :class="`reliability-tag--${getReliabilityClass(text)}`"
              >
                {{ text }}
              </a-tag>
              <span v-else>-</span>
            </template>
            <template v-if="column.key === 'operation'">
              <a-space :size="8">
                <a-button size="small" class="table-op-btn" @click="handleChart(record)">行情</a-button>
                <a-button
                  v-if="analysisMode === 'backtest'"
                  size="small"
                  class="table-op-btn"
                  @click="handleBacktestDetail(record)"
                >
                  回测详情
                </a-button>
              </a-space>
            </template>
          </template>
        </a-table>
      </div>
    </div>
    
    <!-- 策略说明抽屉 -->
    <a-drawer
      title="动量策略 (Momentum)"
      placement="right"
      :closable="true"
      v-model:visible="infoVisible"
      width="400"
    >
      <div class="strategy-info">
        <h3>基本原理</h3>
        <p>动量策略（Momentum Strategy）基于金融市场中常见的“惯性”现象，即：<strong>过去一段时间内表现好的资产，在未来一段时间内倾向于继续表现良好</strong>；反之亦然。核心思想是“追涨杀跌”。</p>
        
        <h3>交易信号判断</h3>
        <p>动量值反映了股票相对于 N 天前的涨跌幅。计算公式：<code>(今日收盘价 - N天前收盘价) / N天前收盘价</code></p>
        <ul>
          <li><strong>强势信号</strong>：动量值 > 设定的阈值 (如 5%)。代表股票处于明显的上升趋势。</li>
          <li><strong>弱势信号</strong>：动量值 < -设定的阈值。代表股票处于明显的下跌趋势。</li>
        </ul>

        <a-divider />

        <h3>模式说明</h3>
        <h4>实时信号</h4>
        <p>根据设定的“回望天数”和“阈值”，扫描当前满足强势或弱势信号的股票。</p>
        
        <h4>历史回测</h4>
        <p>设定“回望天数”计算动量。策略回测的交易规则为：</p>
        <ul>
          <li><strong>买入</strong>：当动量值从负数转为正数时，即趋势由跌转涨，触发买入。</li>
          <li><strong>卖出</strong>：当动量值从正数转为负数时，即趋势由涨转跌，触发卖出。</li>
        </ul>
        <p>最终统计过去 N 年内，该“顺势而为”策略带来的<strong>累计收益率</strong>、<strong>交易频率</strong>及通过 T 检验计算出的<strong>信号可靠度</strong>。</p>
        
        <a-alert message="量化交易提示" type="info" show-icon>
          <template #description>
            动量策略在单边趋势行情（牛市或熊市）中表现极佳，但在震荡市（牛皮市）中可能会因为频繁错误发出“突破”信号而导致反复亏损（即“被来回打脸”）。因此选择合适的回望周期至关重要。
          </template>
        </a-alert>
      </div>
    </a-drawer>
    
    <a-drawer
      :title="`个股历史行情 - ${currentStockName} (${currentStockCode})`"
      width="1200"
      v-model:visible="chartVisible"
      destroy-on-close
    >
      <StockHistoryChart
        :stockCode="currentStockCode"
        :stockName="currentStockName"
      />
    </a-drawer>

    <a-modal
      v-model:visible="backtestDetailVisible"
      :title="`${currentStockName} (${currentStockCode}) 动量策略回测详情`"
      width="calc(100vw - 64px)"
      :style="{ top: '2vh', paddingBottom: 0 }"
      :body-style="{ height: 'calc(88vh - 55px)', maxHeight: 'calc(88vh - 55px)', overflow: 'hidden', padding: '16px 20px' }"
      :footer="null"
      destroy-on-close
    >
      <BacktestDetailChart v-if="backtestDetailRequest" :request="backtestDetailRequest" />
    </a-modal>
  </div>
</template>

<script lang="ts" setup>
import { ref, reactive, onMounted, onBeforeUnmount, computed, nextTick } from 'vue';
import { createTablePagination } from '@/utils/table';
import {
  getMomentumPage,
  getMomentumBacktestPage,
  type StockTradeSignalVO,
  type StockTradeBacktestVO,
  type StockStrategyBacktestDetailReqVO,
} from '@/api/stock';
import { getWatchlistGroups, type WatchlistGroupVO } from '@/api/watchlist';
import StockHistoryChart from '@/views/stock-data/components/StockHistoryChart.vue';
import BacktestDetailChart from './components/BacktestDetailChart.vue';
import { InfoCircleOutlined } from '@ant-design/icons-vue';

const analysisMode = ref('signal');
const infoVisible = ref(false);
const searchFormWrapperRef = ref<HTMLElement>();
const backtestSubmitWrapped = ref(false);
let searchFormResizeObserver: ResizeObserver | null = null;

const loading = ref(false);
const dataSource = ref<any[]>([]);
const backtestLastTime = ref<string>();
const reliabilityOptions = ['高', '中', '低', '低(方差0)', '样本不足'];
const isLoggedIn = ref(!!localStorage.getItem('token'));
const watchlistGroupsLoading = ref(false);
const queryParams = reactive<any>({
  market: 'sh',
  code: '',
  lookbackDays: 20,
  threshold: 5,
  signal: undefined,
  watchlistGroupId: undefined,
  recentYears: 2,
  reliability: undefined,
});

const watchlistGroups = ref<WatchlistGroupVO[]>([]);

const loadWatchlistGroups = async () => {
  if (!isLoggedIn.value || watchlistGroupsLoading.value) {
    return;
  }
  watchlistGroupsLoading.value = true;
  try {
    const res = await getWatchlistGroups();
    if (res.data.success) {
      watchlistGroups.value = res.data.data;
    }
  } catch (error) {
    console.error('加载自选分组失败:', error);
  } finally {
    watchlistGroupsLoading.value = false;
  }
};

const pagination = createTablePagination(10);

// 图表弹窗
const chartVisible = ref(false);
const currentStockCode = ref('');
const currentStockName = ref('');
const backtestDetailVisible = ref(false);
const backtestDetailRequest = ref<StockStrategyBacktestDetailReqVO>();

// 排序状态
const sortState = ref<string[]>([]);
const momentumBacktestSortFields = new Set([
  'code',
  'name',
  'latestPrice',
  'pir',
  'tradeCount',
  'winRate',
  'pValue',
  'reliability',
  'totalReturn'
]);

const columns = computed(() => {
  const baseColumns = [
    { title: '股票代码', dataIndex: 'code', key: 'code' },
    { title: '股票名称', dataIndex: 'name', key: 'name' },
    { title: '最新价', dataIndex: 'latestPrice', key: 'latestPrice', sorter: true, showSorterTooltip: false },
    { title: '价格区间', dataIndex: 'pir', key: 'pir', sorter: true, showSorterTooltip: false },
  ];

  if (analysisMode.value === 'signal') {
    baseColumns.push(
      { title: '动量值(%)', dataIndex: 'momentumValue', key: 'momentumValue', sorter: true, showSorterTooltip: false, defaultSortOrder: 'descend' } as any,
      { title: '交易信号', dataIndex: 'signal', key: 'signal', width: 100 } as any
    );
  } else {
    baseColumns.push(
      { title: '交易次数', dataIndex: 'tradeCount', key: 'tradeCount', sorter: true, width: 120 } as any,
      { title: '胜率', dataIndex: 'winRate', key: 'winRate', sorter: true, width: 100 } as any,
      { title: '显著性(p)', dataIndex: 'pValue', key: 'pValue', sorter: true, width: 130} as any,
      { title: '可靠度', dataIndex: 'reliability', key: 'reliability', width: 90 } as any,
      { 
        title: '累计收益率', 
        dataIndex: 'totalReturn', 
        key: 'totalReturn', 
        sorter: true, 
        defaultSortOrder: 'descend',
        showSorterTooltip: false, 
        width: 130,
      } as any
    );
  }

  baseColumns.push({ title: '操作', key: 'operation', width: analysisMode.value === 'backtest' ? 168 : 95, align: 'center', fixed: 'right' } as any);
  return baseColumns;
});

const tableScrollX = computed(() => analysisMode.value === 'backtest' ? 1150 : 740);

// 信号类型映射
const getSignalLabel = (signal: string) => {
  const map: Record<string, { text: string; class: string }> = {
    'BUY': { text: '强势', class: 'signal-tag-buy' },
    'SELL': { text: '弱势', class: 'signal-tag-sell' },
    'HOLD': { text: '中性', class: 'signal-tag-hold' },
  };
  return map[signal] || { text: signal, class: 'signal-tag-default' };
};

const getReliabilityClass = (val: string) => {
  if (val === '高') return 'high';
  if (val === '中') return 'mid';
  if (val?.startsWith('低')) return 'low';
  return 'default';
};

const formatDateTime = (value?: string) => {
  if (!value) {
    return '-';
  }
  return value.replace('T', ' ').slice(0, 19);
};

const normalizeBacktestSortState = (sorts: string[]) => {
  if (!Array.isArray(sorts) || sorts.length === 0) {
    return ['totalReturn,desc'];
  }

  const normalized = sorts.filter((sortItem) => {
    const [field] = sortItem.split(',');
    return !!field && momentumBacktestSortFields.has(field);
  });

  return normalized.length > 0 ? normalized : ['totalReturn,desc'];
};

const getEffectiveSortState = (sorts: string[]) => {
  if (analysisMode.value === 'backtest') {
    return normalizeBacktestSortState(sorts);
  }
  return sorts.length > 0 ? sorts : ['momentumValue,desc'];
};

const isSameSortState = (left: string[], right: string[]) =>
  left.length === right.length && left.every((item, index) => item === right[index]);

const updateBacktestSubmitWrapped = () => {
  nextTick(() => {
    if (analysisMode.value !== 'backtest') {
      backtestSubmitWrapped.value = false;
      return;
    }

    const formEl = searchFormWrapperRef.value?.querySelector('.strategy-search-form') as HTMLElement | null;
    const submitEl = formEl?.querySelector('.strategy-search-form-submit') as HTMLElement | null;
    if (!formEl || !submitEl) {
      backtestSubmitWrapped.value = false;
      return;
    }

    const itemElements = Array.from(formEl.children).filter(
      (element): element is HTMLElement => element instanceof HTMLElement && element.classList.contains('ant-form-item')
    );
    if (itemElements.length === 0) {
      backtestSubmitWrapped.value = false;
      return;
    }

    const firstRowTop = Math.min(...itemElements.map((element) => element.offsetTop));
    backtestSubmitWrapped.value = submitEl.offsetTop > firstRowTop;
  });
};

const fetchData = async () => {
  loading.value = true;
  try {
    let responseData;
    if (analysisMode.value === 'signal') {
      const activeSortState = sortState.value.length > 0 ? sortState.value : ['momentumValue,desc'];
      const { data } = await getMomentumPage({
        market: queryParams.market,
        code: queryParams.code,
        lookbackDays: queryParams.lookbackDays,
        threshold: queryParams.threshold,
        signal: queryParams.signal,
        watchlistGroupId: queryParams.watchlistGroupId,
        page: pagination.current - 1,
        size: pagination.pageSize,
        sort: activeSortState,
      });
      responseData = data;
    } else {
      const activeSortState = normalizeBacktestSortState(sortState.value);
      const { data } = await getMomentumBacktestPage({
        market: queryParams.market,
        code: queryParams.code,
        lookbackDays: queryParams.lookbackDays,
        recentYears: queryParams.recentYears,
        reliability: queryParams.reliability,
        watchlistGroupId: queryParams.watchlistGroupId,
        page: pagination.current - 1,
        size: pagination.pageSize,
        sort: activeSortState,
      });
      responseData = data;
    }

    if (responseData.success || responseData.code === 0) {
      const content = responseData.data.content as any[];
      dataSource.value = content;
      pagination.total = responseData.data.totalElements;
      backtestLastTime.value = analysisMode.value === 'backtest'
        ? content.find((item) => item.lastTime)?.lastTime
        : undefined;
    }
  } catch (error) {
    console.error(error);
  } finally {
    loading.value = false;
  }
};

const setAnalysisMode = (mode: 'signal' | 'backtest') => {
  if (analysisMode.value === mode) return;
  analysisMode.value = mode;
  handleModeChange();
};

const handleModeChange = () => {
  pagination.current = 1;
  sortState.value = analysisMode.value === 'backtest' ? ['totalReturn,desc'] : [];
  if (analysisMode.value !== 'backtest') {
    backtestLastTime.value = undefined;
  }
  updateBacktestSubmitWrapped();
  fetchData();
};

const handleSearch = () => {
  pagination.current = 1;
  fetchData();
};

const handleTableChange = (pag: any, _filters: any, sorter: any) => {
  pagination.pageSize = pag.pageSize;

  const previousSortState = getEffectiveSortState(sortState.value);
  let nextSortState: string[];
  if (sorter.field && sorter.order) {
    const order = sorter.order === 'ascend' ? 'asc' : 'desc';
    const rawSortState = [`${sorter.field},${order}`];
    nextSortState = analysisMode.value === 'backtest'
      ? normalizeBacktestSortState(rawSortState)
      : rawSortState;
  } else {
    nextSortState = analysisMode.value === 'backtest' ? ['totalReturn,desc'] : [];
  }

  const nextEffectiveSortState = getEffectiveSortState(nextSortState);
  pagination.current = isSameSortState(previousSortState, nextEffectiveSortState) ? pag.current : 1;
  sortState.value = nextSortState;

  fetchData();
};

const handleChart = (record: StockTradeSignalVO | StockTradeBacktestVO) => {
  currentStockCode.value = record.code;
  currentStockName.value = record.name;
  chartVisible.value = true;
};

const handleBacktestDetail = (record: StockTradeBacktestVO) => {
  currentStockCode.value = record.code;
  currentStockName.value = record.name;
  backtestDetailRequest.value = {
    code: record.code,
    strategyType: 'MOMENTUM',
    recentYears: queryParams.recentYears,
    lookbackDays: queryParams.lookbackDays,
  };
  backtestDetailVisible.value = true;
};

onMounted(async () => {
  isLoggedIn.value = !!localStorage.getItem('token');
  if (searchFormWrapperRef.value && typeof ResizeObserver !== 'undefined') {
    searchFormResizeObserver = new ResizeObserver(() => {
      updateBacktestSubmitWrapped();
    });
    searchFormResizeObserver.observe(searchFormWrapperRef.value);
  }
  updateBacktestSubmitWrapped();
  fetchData();
  if (isLoggedIn.value) {
    await loadWatchlistGroups();
  }
});

onBeforeUnmount(() => {
  searchFormResizeObserver?.disconnect();
});
</script>

<style scoped>
.momentum-container {
  padding: 0;
  width: 100%;
}

/* 顶部独立模式切换与操作栏 */
.strategy-mode-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  gap: 16px;
  flex-wrap: wrap;
}

.strategy-mode-bar__left {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.strategy-mode-tabs {
  display: flex;
  gap: 6px;
  background: #f1f5f9;
  padding: 4px;
  border-radius: 10px;
}

.strategy-mode-tab-btn {
  border: none;
  background: transparent;
  padding: 5px 16px;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 500;
  color: #64748b;
  cursor: pointer;
  transition: all 0.2s ease;
}

.strategy-mode-tab-btn:hover {
  color: #0f172a;
}

.strategy-mode-tab-btn.active {
  background: #0f172a;
  color: #ffffff;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.1);
}

.refresh-time-text {
  font-size: 12px;
  color: #64748b;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
}

.strategy-mode-bar__right {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.strategy-meta-divider {
  width: 1px;
  height: 14px;
  background-color: #cbd5e1;
}

.strategy-help-link {
  font-size: 13px;
  color: #64748b;
  padding: 0;
  display: flex;
  align-items: center;
  gap: 4px;
}

.strategy-help-link:hover {
  color: #0f172a;
}

/* 主数据表格卡片 */
.table-card {
  background: #ffffff;
  border-radius: 12px;
  border: 1px solid rgba(0, 0, 0, 0.06);
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
  overflow: hidden;
}

.table-toolbar {
  padding: 16px 16px 14px 16px;
}

.strategy-search-form--signal {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  width: 100%;
  row-gap: 14px;
}

.strategy-search-form--signal :deep(.ant-form-item) {
  margin-inline-end: 18px;
  margin-bottom: 0;
}

.strategy-search-form-submit {
  margin-inline-start: auto;
  margin-inline-end: 0 !important;
}

.strategy-search-form-submit :deep(.ant-form-item-control-input-content) {
  display: flex;
  justify-content: flex-end;
}

.strategy-search-form-submit--wrapped {
  flex: 0 0 100%;
  margin-inline-end: 0;
}

.strategy-search-form-submit--wrapped :deep(.ant-form-item-control-input-content) {
  display: flex;
  justify-content: flex-end;
}

.stock-code-tag {
  background: #f1f5f9 !important;
  border: none !important;
  color: #475569;
  font-weight: 500;
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 4px;
}

.signal-tag {
  border: none !important;
  font-weight: 500;
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 4px;
}

.signal-tag-buy {
  background-color: #fee2e2 !important;
  color: #dc2626 !important;
}

.signal-tag-sell {
  background-color: #dcfce7 !important;
  color: #16a34a !important;
}

.signal-tag-hold {
  background-color: #f1f5f9 !important;
  color: #64748b !important;
}

.signal-tag-default {
  background-color: #f1f5f9 !important;
  color: #64748b !important;
}

.reliability-tag {
  border: none !important;
  font-weight: 500;
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 4px;
}

.reliability-tag--high {
  background-color: #fee2e2 !important;
  color: #dc2626 !important;
}

.reliability-tag--mid {
  background-color: #fef3c7 !important;
  color: #d97706 !important;
}

.reliability-tag--low {
  background-color: #f1f5f9 !important;
  color: #64748b !important;
}

.reliability-tag--default {
  background-color: #f1f5f9 !important;
  color: #94a3b8 !important;
}

.strategy-info h3 {
  margin-top: 16px;
  margin-bottom: 8px;
  color: #0f172a;
  font-weight: 600;
}

.strategy-info h4 {
  margin-top: 12px;
  margin-bottom: 6px;
  color: #0f172a;
  font-weight: 600;
}

.strategy-info p {
  color: #475569;
  line-height: 1.6;
  margin-bottom: 12px;
}

.strategy-info ul {
  padding-left: 20px;
  color: #475569;
  line-height: 1.6;
}

.strategy-info li {
  margin-bottom: 6px;
}

.strategy-info code {
  background-color: #f1f5f9;
  padding: 2px 6px;
  border-radius: 4px;
  color: #0f172a;
  font-size: 0.9em;
  border: 1px solid #e2e8f0;
}
</style>
