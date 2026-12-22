<template>
  <div class="fund-chart-wrapper">
    <!-- 顶部工具栏：时间区间 + MA 均线开关与图例 -->
    <div class="chart-toolbar">
      <a-segmented
        :value="timeRange"
        size="small"
        :options="[
          { label: '近1月', value: '1M' },
          { label: '近3月', value: '3M' },
          { label: '近6月', value: '6M' },
          { label: '近1年', value: '1Y' },
          { label: '近3年', value: '3Y' },
          { label: '全部', value: 'ALL' },
        ]"
        @change="(val: string | number) => changeRange(val as '1M' | '3M' | '6M' | '1Y' | '3Y' | 'ALL')"
      />

      <!-- 实时均线数值展示 -->
      <div class="ma-legend-bar" v-if="enableMA && currentMA">
        <span class="ma-label">均线:</span>
        <span class="ma-item ma5">MA5: {{ currentMA.ma5 }}</span>
        <span class="ma-item ma10">MA10: {{ currentMA.ma10 }}</span>
        <span class="ma-item ma20">MA20: {{ currentMA.ma20 }}</span>
        <span class="ma-item ma60">MA60: {{ currentMA.ma60 }}</span>
      </div>
    </div>

    <!-- ECharts 容器 -->
    <div class="fund-echart-box" ref="chartContainer"></div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted, watch } from 'vue';
import * as echarts from 'echarts';
import { getFundNetValues, type StockFundNetValue } from '@/api/fund';
import { chartTooltipTheme } from '@/utils/chartTheme';

const props = withDefaults(defineProps<{
  fundCode: string;
  showMA?: boolean;
}>(), {
  showMA: true
});

const timeRange = ref<'1M' | '3M' | '6M' | '1Y' | '3Y' | 'ALL'>('1Y');
const enableMA = ref(true);
const chartContainer = ref<HTMLElement | null>(null);
let chartInstance: echarts.ECharts | null = null;
let resizeObserver: ResizeObserver | null = null;

let rawNetValueList: StockFundNetValue[] = [];
const currentMA = ref<{ ma5: string | number; ma10: string | number; ma20: string | number; ma60: string | number } | null>(null);

const changeRange = (range: '1M' | '3M' | '6M' | '1Y' | '3Y' | 'ALL') => {
  timeRange.value = range;
  if (rawNetValueList.length > 0) {
    renderChart(rawNetValueList);
  }
};

const initChart = () => {
  if (chartContainer.value && !chartInstance) {
    chartInstance = echarts.init(chartContainer.value);

    if (resizeObserver) resizeObserver.disconnect();
    resizeObserver = new ResizeObserver(() => {
      chartInstance?.resize();
    });
    resizeObserver.observe(chartContainer.value);
  }
};

const calculateMA = (dayCount: number, data: number[]) => {
  const result: (number | string)[] = [];
  for (let i = 0; i < data.length; i++) {
    if (i < dayCount - 1) {
      result.push('-');
      continue;
    }
    let sum = 0;
    for (let j = 0; j < dayCount; j++) {
      sum += data[i - j] ?? 0;
    }
    result.push(Number((sum / dayCount).toFixed(4)));
  }
  return result;
};

const fetchNetValues = async () => {
  if (!props.fundCode) return;

  try {
    const res = await getFundNetValues(props.fundCode);
    const data = res.data?.data;
    if (data && data.length > 0) {
      rawNetValueList = data;
      renderChart(data);
    } else {
      chartInstance?.clear();
      currentMA.value = null;
    }
  } catch (error) {
    console.error('Failed to fetch fund net values:', error);
  }
};

const cleanDate = (dateStr?: string) => {
  if (!dateStr) return '';
  return dateStr.split('T')[0]!.split(' ')[0]!;
};

const getRangeStartIndex = (data: StockFundNetValue[]) => {
  if (timeRange.value === 'ALL' || data.length === 0) return 0;

  const lastDateStr = data[data.length - 1]?.navDate;
  if (!lastDateStr) return 0;

  const lastDate = new Date(cleanDate(lastDateStr));
  if (isNaN(lastDate.getTime())) return 0;

  const targetDate = new Date(lastDate);
  if (timeRange.value === '1M') targetDate.setMonth(targetDate.getMonth() - 1);
  else if (timeRange.value === '3M') targetDate.setMonth(targetDate.getMonth() - 3);
  else if (timeRange.value === '6M') targetDate.setMonth(targetDate.getMonth() - 6);
  else if (timeRange.value === '1Y') targetDate.setFullYear(targetDate.getFullYear() - 1);
  else if (timeRange.value === '3Y') targetDate.setFullYear(targetDate.getFullYear() - 3);

  const targetDateStr = targetDate.toISOString().split('T')[0]!;
  const idx = data.findIndex(item => cleanDate(item.navDate) >= targetDateStr);
  return idx === -1 ? data.length : idx;
};

const renderChart = (allData: StockFundNetValue[]) => {
  if (!chartInstance) initChart();

  if (allData.length === 0) {
    chartInstance?.clear();
    return;
  }

  // 先基于全量历史净值计算均线，再按所选时间区间切片，避免短区间左侧均线断裂或缺失
  const allValues = allData.map(item => item.unitNav || 0);
  const fullMa5 = calculateMA(5, allValues);
  const fullMa10 = calculateMA(10, allValues);
  const fullMa20 = calculateMA(20, allValues);
  const fullMa60 = calculateMA(60, allValues);

  const startIdx = getRangeStartIndex(allData);
  const data = allData.slice(startIdx);
  if (data.length === 0) {
    chartInstance?.clear();
    return;
  }

  const dates = data.map(item => cleanDate(item.navDate));
  const values = allValues.slice(startIdx);
  const ma5 = fullMa5.slice(startIdx);
  const ma10 = fullMa10.slice(startIdx);
  const ma20 = fullMa20.slice(startIdx);
  const ma60 = fullMa60.slice(startIdx);

  const lastIdx = data.length - 1;
  if (lastIdx >= 0) {
    currentMA.value = {
      ma5: ma5[lastIdx] ?? '-',
      ma10: ma10[lastIdx] ?? '-',
      ma20: ma20[lastIdx] ?? '-',
      ma60: ma60[lastIdx] ?? '-',
    };
  }

  const series: any[] = [
    {
      name: '单位净值',
      type: 'line',
      data: values,
      smooth: true,
      showSymbol: false,
      lineStyle: { width: 2, color: '#0F172A' },
      itemStyle: { color: '#0F172A' },
      z: 3,
      areaStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(15, 23, 42, 0.08)' },
          { offset: 1, color: 'rgba(15, 23, 42, 0.005)' }
        ])
      }
    }
  ];

  if (enableMA.value) {
    series.push(
      {
        name: 'MA5',
        type: 'line',
        data: ma5,
        smooth: true,
        showSymbol: false,
        lineStyle: { width: 1.2, color: '#3B82F6' },
        itemStyle: { color: '#3B82F6' }
      },
      {
        name: 'MA10',
        type: 'line',
        data: ma10,
        smooth: true,
        showSymbol: false,
        lineStyle: { width: 1.2, color: '#F59E0B' },
        itemStyle: { color: '#F59E0B' }
      },
      {
        name: 'MA20',
        type: 'line',
        data: ma20,
        smooth: true,
        showSymbol: false,
        lineStyle: { width: 1.2, color: '#EC4899' },
        itemStyle: { color: '#EC4899' }
      },
      {
        name: 'MA60',
        type: 'line',
        data: ma60,
        smooth: true,
        showSymbol: false,
        lineStyle: { width: 1.2, color: '#10B981' },
        itemStyle: { color: '#10B981' }
      }
    );
  }

  const option = {
    animation: false,
    tooltip: {
      show: true,
      trigger: 'axis',
      axisPointer: {
        type: 'cross',
        lineStyle: { type: 'dashed', color: chartTooltipTheme.axisPointerColor || '#999' },
        label: {
          backgroundColor: chartTooltipTheme.backgroundColor,
          color: chartTooltipTheme.primaryTextColor,
          borderColor: chartTooltipTheme.borderColor,
          borderWidth: 1,
          padding: [4, 8],
          fontSize: 11,
          shadowBlur: 4,
          shadowColor: chartTooltipTheme.shadowColor,
          borderRadius: chartTooltipTheme.axisPointerLabelRadius
        }
      },
      textStyle: { fontSize: 12, color: chartTooltipTheme.primaryTextColor },
      padding: 10,
      backgroundColor: chartTooltipTheme.backgroundColor,
      borderColor: chartTooltipTheme.borderColor,
      borderWidth: 1,
      extraCssText: `border-radius: ${chartTooltipTheme.tooltipBorderRadius}px; box-shadow: 0 8px 20px rgba(0,0,0,0.08);`,
      formatter: (params: any[]) => {
        if (!params || params.length === 0) return '';
        let res = `<div style="font-weight:bold;margin-bottom:6px;font-size:12px;color:${chartTooltipTheme.primaryTextColor};">${params[0].name}</div>`;
        let m5 = '-';
        let m10 = '-';
        let m20 = '-';
        let m60 = '-';

        params.forEach((param: any) => {
          if (param.value !== undefined && param.value !== null && param.value !== '-') {
            const valStr = typeof param.value === 'number' ? param.value.toFixed(4) : param.value;
            if (param.seriesName === 'MA5') m5 = valStr;
            if (param.seriesName === 'MA10') m10 = valStr;
            if (param.seriesName === 'MA20') m20 = valStr;
            if (param.seriesName === 'MA60') m60 = valStr;

            res += `<div style="display:flex;justify-content:space-between;gap:16px;margin-bottom:2px;font-size:11px;">
              <span style="color:${chartTooltipTheme.secondaryTextColor};">${param.seriesName}:</span>
              <span style="font-weight:600;color:${param.color};">${valStr}</span>
            </div>`;
          }
        });

        if (m5 !== '-') {
          currentMA.value = { ma5: m5, ma10: m10, ma20: m20, ma60: m60 };
        }

        return `<div style="min-width:140px;">${res}</div>`;
      }
    },
    grid: {
      left: 50,
      right: 15,
      top: 18,
      bottom: 34,
      containLabel: false
    },
    dataZoom: [
      {
        type: 'inside',
        zoomLock: false,
      },
      {
        type: 'slider',
        show: true,
        height: 8,
        bottom: 4,
        borderColor: 'transparent',
        backgroundColor: '#f1f5f9',
        fillerColor: 'rgba(148, 163, 184, 0.45)',
        handleSize: '100%',
        handleStyle: {
          color: '#94a3b8',
          borderColor: '#cbd5e1'
        },
        moveHandleSize: 0,
        showDetail: false,
        zoomLock: false,
        showDataShadow: false,
      }
    ],
    xAxis: {
      type: 'category',
      data: dates,
      axisLine: { lineStyle: { color: '#e2e8f0' } },
      axisTick: { show: false },
      axisLabel: {
        fontSize: 10,
        color: '#94a3b8',
        margin: 8,
      }
    },
    yAxis: {
      type: 'value',
      scale: true,
      splitLine: { lineStyle: { type: 'dashed', color: '#f1f5f9' } },
      axisLabel: {
        fontSize: 10,
        color: '#94a3b8',
        formatter: (val: number) => val.toFixed(4)
      }
    },
    series: series
  };

  chartInstance?.setOption(option, true);
};

watch(() => props.fundCode, () => {
  fetchNetValues();
});

onMounted(() => {
  initChart();
  fetchNetValues();
});

onUnmounted(() => {
  if (resizeObserver) resizeObserver.disconnect();
  if (chartInstance) chartInstance.dispose();
});
</script>

<style scoped>
.fund-chart-wrapper {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.fund-net-value-chart {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.fund-echart-box {
  width: 100%;
  flex: 1;
  min-height: 220px;
}
</style>
