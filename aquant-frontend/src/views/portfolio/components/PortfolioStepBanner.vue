<template>
  <a-card
    class="step-guide-banner"
    :body-style="{
      padding: '18px 24px',
      display: 'flex',
      alignItems: 'center',
      justifyContent: 'space-between',
      gap: '24px'
    }"
  >
    <a-steps :current="currentStep" class="portfolio-banner-steps">
      <a-step
        class="clickable-step"
        title="1. 添加券商账户"
        description="关联券商资金账户"
        @click="emit('stepClick', 1)"
      />

      <a-step
        class="clickable-step"
        description="文件导入或券商同步"
        @click="tradeDropdownOpen = !tradeDropdownOpen"
      >
        <template #title>
          <a-dropdown
            v-model:open="tradeDropdownOpen"
            :trigger="['click']"
            placement="bottomLeft"
          >
            <span class="step-dropdown-trigger" @click.stop>
              <span>2. 导入 / 同步流水</span>
              <down-outlined class="step-dropdown-arrow" />
            </span>
            <template #overlay>
              <a-menu class="step-action-menu">
                <a-menu-item key="import" @click="handleSelectImport">
                  <upload-outlined />
                  <span class="menu-item-label">文件导入</span>
                  <span class="menu-item-hint">前往数据导入页</span>
                </a-menu-item>

                <a-menu-item key="sync" @click="handleSelectSync">
                  <sync-outlined />
                  <span class="menu-item-label">券商同步</span>
                  <span class="menu-item-hint">前往交易流水页</span>
                </a-menu-item>
              </a-menu>
            </template>
          </a-dropdown>
        </template>
      </a-step>

      <a-step
        class="clickable-step"
        title="3. 查看持仓"
        description="查看持仓与收益情况"
        @click="emit('stepClick', 3)"
      />
    </a-steps>

    <div class="banner-action-side">
      <a-dropdown v-if="isTradeCta" :trigger="['click']" placement="bottomRight">
        <a-button type="primary" block>
          <span>{{ dynamicCtaText }}</span>
          <down-outlined class="btn-arrow" />
        </a-button>
        <template #overlay>
          <a-menu class="step-action-menu">
            <a-menu-item key="cta-import" @click="emit('importClick')">
              <upload-outlined />
              <span class="menu-item-label">文件导入</span>
              <span class="menu-item-hint">前往数据导入页</span>
            </a-menu-item>

            <a-menu-item key="cta-sync" @click="emit('syncClick')">
              <sync-outlined />
              <span class="menu-item-label">券商同步</span>
              <span class="menu-item-hint">前往交易流水页</span>
            </a-menu-item>
          </a-menu>
        </template>
      </a-dropdown>

      <a-button v-else type="primary" block @click="emit('ctaClick')">
        <span>{{ dynamicCtaText }}</span>
        <arrow-right-outlined class="btn-arrow" />
      </a-button>
      <div class="banner-sub-text">{{ dynamicCtaSubText }}</div>
    </div>
  </a-card>
</template>

<script lang="ts" setup>
import { computed, ref } from 'vue';
import {
  DownOutlined,
  UploadOutlined,
  SyncOutlined,
  ArrowRightOutlined
} from '@ant-design/icons-vue';

const props = withDefaults(
  defineProps<{
    hasAccount?: boolean;
    hasTrade?: boolean;
    ctaText?: string;
    ctaSubText?: string;
  }>(),
  {
    hasAccount: false,
    hasTrade: false
  }
);

const emit = defineEmits<{
  (e: 'stepClick', stepNumber: number): void;
  (e: 'ctaClick'): void;
  (e: 'importClick'): void;
  (e: 'syncClick'): void;
}>();

const tradeDropdownOpen = ref(false);

const handleSelectImport = () => {
  tradeDropdownOpen.value = false;
  emit('importClick');
};

const handleSelectSync = () => {
  tradeDropdownOpen.value = false;
  emit('syncClick');
};

const currentStep = computed(() => {
  if (!props.hasAccount) return 0;
  if (!props.hasTrade) return 1;
  return 2;
});

const isTradeCta = computed(() => !props.ctaText && props.hasAccount && !props.hasTrade);

const dynamicCtaText = computed(() => {
  if (props.ctaText) return props.ctaText;
  if (!props.hasAccount) return '添加账户';
  if (!props.hasTrade) return '导入 / 同步';
  return '查看持仓';
});

const dynamicCtaSubText = computed(() => {
  if (props.ctaSubText) return props.ctaSubText;
  if (!props.hasAccount) return '请绑定券商资金账户';
  if (!props.hasTrade) return '支持文件导入或券商同步';
  return '已完成全部设置，开始管理您的持仓';
});
</script>

<style scoped>
.step-guide-banner {
  margin-bottom: 20px;
}

.step-guide-banner :deep(.ant-card-body)::before,
.step-guide-banner :deep(.ant-card-body)::after {
  display: none;
}

.portfolio-banner-steps {
  flex: 1;
  max-width: 820px;
}

.clickable-step {
  cursor: pointer;
  transition: opacity 0.2s ease;
}

.clickable-step:hover {
  opacity: 0.85;
}

.step-dropdown-trigger {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.step-dropdown-arrow {
  font-size: 11px;
  color: #64748b;
}

.menu-item-label {
  margin-left: 8px;
  font-weight: 500;
  color: #0f172a;
}

.menu-item-hint {
  margin-left: 10px;
  font-size: 12px;
  color: #94a3b8;
}

.banner-action-side {
  display: flex;
  flex-direction: column;
  align-items: center;
  flex-shrink: 0;
  min-width: 170px;
}

.btn-arrow {
  margin-left: 6px;
}

.banner-sub-text {
  font-size: 11px;
  color: #94a3b8;
  margin-top: 6px;
  text-align: center;
  white-space: nowrap;
}

@media (max-width: 1100px) {
  .step-guide-banner :deep(.ant-card-body) {
    flex-direction: column;
    align-items: stretch !important;
  }

  .banner-action-side {
    align-items: flex-start;
    width: 100%;
  }
}
</style>
