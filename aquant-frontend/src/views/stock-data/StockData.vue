<template>
  <div class="stock-terminal-layout">
    <!-- 顶部全局操作区 (传送至卡片外部顶部) -->
    <Teleport to="#page-header-extra" v-if="isMounted">
      <div class="page-header-extra-actions">
        <span class="refresh-time-text" v-if="lastRefreshTime">
          更新于 {{ lastRefreshTime }}
        </span>
        <a-button
          :loading="refreshLoading"
          @click="handleRefresh"
          title="刷新全市场行情"
        >
          <template #icon>
            <sync-outlined />
          </template>
        </a-button>
      </div>
    </Teleport>

    <!-- 左侧列表栏 -->
    <a-card
      class="stock-terminal-sidebar"
      :body-style="{ padding: '14px 12px', flex: 1, display: 'flex', flexDirection: 'column', minHeight: 0, overflow: 'hidden' }"
    >
      <!-- 顶部搜索框 -->
      <div class="sidebar-search-box">
        <a-input
          v-model:value="searchKeyword"
          placeholder="搜索股票 / 代码"
          allow-clear
          @pressEnter="handleSearch"
          @change="handleSearch"
        >
          <template #prefix>
            <search-outlined style="color: #94a3b8;" />
          </template>
        </a-input>
      </div>

      <!-- 股票列表 -->
      <a-list
        v-if="filteredStockList.length > 0"
        :data-source="filteredStockList"
        :split="false"
        size="small"
        class="sidebar-stock-list"
      >
        <template #renderItem="{ item: stock, index }">
          <a-list-item
            class="sidebar-stock-item"
            :class="{ 'sidebar-stock-item--active': selectedStock?.code === stock.code }"
            @click="selectStock(stock)"
          >
            <!-- 序号 -->
            <span class="stock-rank" :class="{ 'stock-rank--top': index < 3 }">
              {{ (pagination.current - 1) * pagination.pageSize + index + 1 }}
            </span>

            <!-- 股票信息 -->
            <div class="stock-meta">
              <div class="stock-name" :title="stock.name">{{ stock.name }}</div>
              <div class="stock-code">{{ stock.code }}</div>
            </div>

            <!-- 涨跌幅 -->
            <div class="stock-change" :class="getPriceColorClass(stock.changePercent)">
              {{ stock.changePercent > 0 ? '+' : '' }}{{ stock.changePercent != null ? stock.changePercent.toFixed(2) + '%' : '-' }}
            </div>
          </a-list-item>
        </template>
      </a-list>

      <!-- 空状态或加载状态 -->
      <div v-else-if="loading" class="sidebar-loading">
        <a-spin size="small" />
      </div>
      <a-empty v-else description="暂无匹配股票" class="sidebar-empty" />

      <!-- 底部简易分页器 -->
      <div class="sidebar-pagination">
        <a-pagination
          v-model:current="pagination.current"
          :total="pagination.total"
          :page-size="pagination.pageSize"
          size="small"
          simple
          @change="handlePageChange"
        />
      </div>
    </a-card>

    <!-- 右侧主看板区 -->
    <a-card
      class="stock-terminal-main"
      :body-style="{ padding: '20px 24px', flex: 1, display: 'flex', flexDirection: 'column', minHeight: 0, overflow: 'hidden' }"
    >
      <!-- 顶部标的概览 Header -->
      <div class="stock-main-header" v-if="selectedStock">
        <div class="header-left">
          <div class="stock-title-row">
            <span class="main-stock-name">{{ selectedStock.name }}</span>
            <span class="main-stock-code">{{ selectedStock.code }}</span>
          </div>
          <div class="stock-price-row">
            <span class="main-latest-price" :class="getPriceColorClass(selectedStock.changePercent)">
              {{ selectedStock.latestPrice != null ? selectedStock.latestPrice.toFixed(2) : '-' }}
            </span>
            <span class="main-change-amount" :class="getPriceColorClass(selectedStock.changePercent)">
              {{ selectedStock.changeAmount != null && selectedStock.changeAmount > 0 ? '+' : '' }}{{ selectedStock.changeAmount != null ? selectedStock.changeAmount.toFixed(2) : '-' }}
            </span>
            <span class="main-change-percent" :class="getPriceColorClass(selectedStock.changePercent)">
              ({{ selectedStock.changePercent != null && selectedStock.changePercent > 0 ? '+' : '' }}{{ selectedStock.changePercent != null ? selectedStock.changePercent.toFixed(2) : '-' }}%)
            </span>
          </div>
        </div>

        <div class="header-right">
          <!-- 加入/管理自选下拉菜单 -->
          <WatchlistActionDropdown
            ref="watchlistActionRef"
            :code="selectedStock.code"
            asset-type="STOCK"
          />
        </div>
      </div>

      <!-- 下部区域：左侧K线图 + 右侧行情数据看板 -->
      <div class="stock-main-body" v-if="selectedStock">
        <!-- 左侧图表区 -->
        <div class="chart-container-section">
          <StockHistoryChart
            :stockCode="currentStockCode"
            :stockName="currentStockName"
          />
        </div>

        <!-- 右侧行情数据看板 -->
        <div class="market-quotes-panel">
          <div class="quotes-panel-title">行情数据</div>
          <div class="quotes-list">
            <div class="quotes-item">
              <span class="quote-label">最高</span>
              <span class="quote-value price-up">{{ selectedStock.highPrice != null ? selectedStock.highPrice.toFixed(2) : '-' }}</span>
            </div>
            <div class="quotes-item">
              <span class="quote-label">最低</span>
              <span class="quote-value price-down">{{ selectedStock.lowPrice != null ? selectedStock.lowPrice.toFixed(2) : '-' }}</span>
            </div>
            <div class="quotes-item">
              <span class="quote-label">今开</span>
              <span class="quote-value">{{ selectedStock.openPrice != null ? selectedStock.openPrice.toFixed(2) : '-' }}</span>
            </div>
            <div class="quotes-item">
              <span class="quote-label">昨收</span>
              <span class="quote-value">{{ selectedStock.prevClose != null ? selectedStock.prevClose.toFixed(2) : '-' }}</span>
            </div>
            <div class="quotes-item">
              <span class="quote-label">成交额</span>
              <span class="quote-value">{{ formatCurrencyAmount(selectedStock.turnover) }}</span>
            </div>
            <div class="quotes-item">
              <span class="quote-label">成交量</span>
              <span class="quote-value">{{ formatVolume(selectedStock.volume) }}</span>
            </div>
            <div class="quotes-item">
              <span class="quote-label">振幅</span>
              <span class="quote-value">{{ calculateAmplitude(selectedStock) }}</span>
            </div>
            <div class="quotes-item" v-if="selectedStock.buyPrice != null">
              <span class="quote-label">买一价</span>
              <span class="quote-value">{{ selectedStock.buyPrice.toFixed(2) }}</span>
            </div>
            <div class="quotes-item" v-if="selectedStock.sellPrice != null">
              <span class="quote-label">卖一价</span>
              <span class="quote-value">{{ selectedStock.sellPrice.toFixed(2) }}</span>
            </div>
            <div class="quotes-item">
              <span class="quote-label">更新时间</span>
              <span class="quote-value quote-time">{{ selectedStock.quoteTime }}</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 无选中股票时空状态 -->
      <a-empty v-else description="请从左侧选择股票查看详情" class="main-terminal-empty" />
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue';
import {
  getStockQuotePage,
  getStockDailyLatest,
  type StockQuoteVO
} from '@/api/stock';
import { message } from 'ant-design-vue';
import StockHistoryChart from './components/StockHistoryChart.vue';
import WatchlistActionDropdown from '@/components/WatchlistActionDropdown.vue';
import { SearchOutlined, SyncOutlined } from '@ant-design/icons-vue';
import { formatCurrencyAmount, formatVolume } from '@/utils/format';

// 挂载状态
const isMounted = ref(false);

const watchlistActionRef = ref<InstanceType<typeof WatchlistActionDropdown> | null>(null);
const refreshLoading = ref(false);
const lastRefreshTime = ref('');

// 搜索关键字
const searchKeyword = ref('');

// 列表与分页
const loading = ref(false);
const dataSource = ref<StockQuoteVO[]>([]);
const pagination = reactive({
  current: 1,
  pageSize: 25,
  total: 0,
});

// 当前选中标的
const selectedStock = ref<StockQuoteVO | null>(null);
const currentStockCode = computed(() => selectedStock.value?.code || '');
const currentStockName = computed(() => selectedStock.value?.name || '');

// 全局分页数据源
const filteredStockList = computed(() => dataSource.value);

// 价格颜色类
const getPriceColorClass = (changePercent: number | undefined | null) => {
  if (changePercent == null) return 'price-neutral';
  return changePercent > 0 ? 'price-up' : changePercent < 0 ? 'price-down' : 'price-neutral';
};

// 计算振幅: (最高 - 最低) / 昨收 * 100
const calculateAmplitude = (stock: StockQuoteVO) => {
  if (stock.highPrice == null || stock.lowPrice == null || !stock.prevClose) return '-';
  const amp = ((stock.highPrice - stock.lowPrice) / stock.prevClose) * 100;
  return `${amp.toFixed(2)}%`;
};

// 获取最新同步时间
const fetchRefreshTime = async () => {
  try {
    const res = await getStockDailyLatest();
    if (res.data.success) {
      lastRefreshTime.value = res.data.data;
    }
  } catch (error) {
    console.error('Failed to fetch refresh time:', error);
  }
};

// 加载全市场股票数据
const fetchData = async (refresh: boolean = false) => {
  loading.value = true;
  try {
    const res = await getStockQuotePage({
      keyword: searchKeyword.value.trim() ? searchKeyword.value.trim() : undefined,
      page: pagination.current - 1,
      size: pagination.pageSize,
      sort: ['changePercent,desc'],
      refresh,
    });
    const { data } = res;
    if (data.success || data.code === 0) {
      const pageResult = data.data;
      dataSource.value = pageResult.content;
      pagination.total = pageResult.totalElements;

      // 如果当前没有选中股票，或选中的股票不在新列表中，默认选中第一项
      if (dataSource.value.length > 0) {
        if (!selectedStock.value || !dataSource.value.some(s => s.code === selectedStock.value?.code)) {
          selectedStock.value = dataSource.value[0] || null;
        }
      } else {
        selectedStock.value = null;
      }
    }
  } catch (error) {
    console.error('Failed to fetch stock data:', error);
  } finally {
    loading.value = false;
  }
};

// 切换选中的股票
const selectStock = (stock: StockQuoteVO) => {
  selectedStock.value = stock;
};

// 搜索操作
const handleSearch = () => {
  pagination.current = 1;
  fetchData();
};

// 分页变化
const handlePageChange = (page: number) => {
  pagination.current = page;
  fetchData();
};

// 刷新最新行情
const handleRefresh = async () => {
  refreshLoading.value = true;
  try {
    await fetchData(true);
    await fetchRefreshTime();
    await watchlistActionRef.value?.refresh();
    message.success('行情数据已刷新');
  } finally {
    refreshLoading.value = false;
  }
};

onMounted(() => {
  isMounted.value = true;
  fetchData();
  fetchRefreshTime();
});
</script>

