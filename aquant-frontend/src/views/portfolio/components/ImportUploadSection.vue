<template>
  <div class="import-upload-card">
    <!-- 3步流程步骤 (垂直排列) -->
    <div class="import-steps-box">
      <a-steps
        direction="vertical"
        size="small"
        :current="targetAccountId ? 1 : 0"
        :items="importSteps"
      />
    </div>

    <!-- 目标账户配置栏 -->
    <div class="import-config-row" v-if="accounts && accounts.length > 0">
      <div class="config-item">
        <span class="config-label">目标账户</span>
        <a-select
          v-model:value="targetAccountId"
          class="config-select account-select"
          placeholder="请选择目标账户"
          style="width: 100%;"
        >
          <a-select-option
            v-for="acc in accounts"
            :key="acc.id"
            :value="acc.id"
          >
            {{ acc.accountName }}
          </a-select-option>
        </a-select>
      </div>
    </div>

    <!-- 拖拽上传区域 -->
    <a-upload-dragger
      class="import-upload-dragger"
      accept=".csv,.xls,.xlsx"
      :multiple="false"
      :show-upload-list="false"
      :before-upload="handleBeforeUpload"
    >
      <p class="ant-upload-drag-icon">
        <cloud-upload-outlined />
      </p>
      <p class="ant-upload-text">将文件拖拽到此处，或点击上传</p>
      <p class="ant-upload-hint">支持 CSV、XLS、XLSX 格式，单文件不超过 5 MB，最多 5000 条记录</p>

      <div class="dropzone-actions">
        <a-button type="primary">
          <template #icon><upload-outlined /></template>
          导入交易文件
        </a-button>

        <a-button
          v-if="!supportsBrokerOriginalFile"
          @click.stop="$emit('downloadTemplate')"
        >
          <template #icon><download-outlined /></template>
          下载模板
        </a-button>
      </div>
    </a-upload-dragger>

    <!-- 底部说明提示 -->
    <a-alert
      type="info"
      show-icon
      :message="currentHintText"
    >
      <template #icon><info-circle-outlined /></template>
    </a-alert>
  </div>
</template>

<script lang="ts" setup>
import { ref, computed, watch } from 'vue';
import { CloudUploadOutlined, UploadOutlined, DownloadOutlined, InfoCircleOutlined } from '@ant-design/icons-vue';
import type { UploadProps } from 'ant-design-vue';
import type { BrokerAccountVO } from '@/types/portfolio';

const props = defineProps<{
  accounts?: BrokerAccountVO[];
  selectedAccountId?: number;
}>();

const emit = defineEmits<{
  (e: 'fileSelected', file: File, accountId?: number): void;
  (e: 'downloadTemplate'): void;
}>();

const importSteps = [
  { title: '选择目标账户', description: '确认要导入数据的券商资金账户' },
  { title: '上传文件', description: '拖拽或点击上传流水文件 (CSV/XLS/XLSX)' },
  { title: '完成导入', description: '系统自动解析校验并同步更新持仓与现金' }
];

const targetAccountId = ref<number | undefined>(props.selectedAccountId);

watch(
  () => props.selectedAccountId,
  (val) => {
    targetAccountId.value = val;
  }
);

watch(
  () => props.accounts,
  (accs) => {
    if (!targetAccountId.value && accs && accs.length > 0 && accs[0]) {
      targetAccountId.value = accs[0].id;
    }
  },
  { immediate: true }
);

const selectedAccountBrokerCode = computed(() => {
  const acc = props.accounts?.find((a) => a.id === targetAccountId.value);
  return (acc?.brokerCode || '').toUpperCase();
});

const supportsBrokerOriginalFile = computed(() =>
  ['CMS', 'EM', 'EASTMONEY'].includes(selectedAccountBrokerCode.value)
);

const currentHintText = computed(() => {
  if (selectedAccountBrokerCode.value === 'CMS') {
    return '招商证券账户请直接上传客户端导出的原始资金流水文件 (XLS/XLSX/CSV)。';
  }
  if (selectedAccountBrokerCode.value === 'EM' || selectedAccountBrokerCode.value === 'EASTMONEY') {
    return '东方财富账户请直接上传客户端导出的原始交割单 (对账单) 文件 (XLSX/CSV)。';
  }
  return '当前账户暂不支持原始券商交割单，请下载 AQuant 标准模板并按规范整理后上传。';
});

const handleBeforeUpload: UploadProps['beforeUpload'] = (file) => {
  emit('fileSelected', file as File, targetAccountId.value);
  return false;
};
</script>

<style scoped>
.import-upload-card {
  background: transparent;
  padding: 4px 0 0;
}

.import-steps-box {
  background: #f8fafc;
  border-radius: 8px;
  padding: 14px 16px 4px;
  margin-bottom: 16px;
  border: 1px solid #f1f5f9;
}

.import-config-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}

.config-item {
  flex: 1;
  min-width: 140px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.config-label {
  font-size: 12px;
  font-weight: 500;
  color: #64748b;
  white-space: nowrap;
}

.import-upload-dragger {
  display: block;
  margin-bottom: 14px;
}

.dropzone-actions {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
}
</style>
