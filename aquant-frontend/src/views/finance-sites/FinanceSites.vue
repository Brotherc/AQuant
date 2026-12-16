<template>
  <div class="finance-sites-page">
    <a-row :gutter="[16, 16]">
      <a-col v-for="site in financeSites" :key="site.url" :xs="24" :sm="12" :xl="8">
        <a
          class="finance-site-link"
          :href="site.url"
          target="_blank"
          rel="noopener noreferrer"
        >
          <a-card
            hoverable
            class="finance-site-card"
            :body-style="{
              padding: '18px',
              display: 'flex',
              alignItems: 'flex-start',
              gap: '14px',
              height: '100%'
            }"
          >
            <div class="finance-site-card__icon">
              <img
                v-if="!brokenSiteIcons[site.url]"
                :src="site.iconUrl"
                :alt="`${site.name} logo`"
                class="finance-site-card__icon-image"
                @error="handleIconError(site.url)"
              />
              <GlobalOutlined v-else />
            </div>
            <div class="finance-site-card__content">
              <div class="finance-site-card__title">
                {{ site.name }}
                <ExportOutlined class="finance-site-card__jump" />
              </div>
              <div class="finance-site-card__desc">{{ site.description }}</div>
              <div class="finance-site-card__url">{{ site.url }}</div>
            </div>
          </a-card>
        </a>
      </a-col>
    </a-row>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue';
import { ExportOutlined, GlobalOutlined } from '@ant-design/icons-vue';

type FinanceSite = {
  name: string;
  url: string;
  description: string;
  iconUrl: string;
};

const createSite = (name: string, url: string, description: string, iconUrl?: string): FinanceSite => ({
  name,
  url,
  description,
  iconUrl: iconUrl ?? `${new URL(url).origin}/favicon.ico`
});

const financeSites = [
  createSite('虎嗅', 'https://www.huxiu.com', '商业、科技与财经资讯入口'),
  createSite('英为财情', 'https://cn.investing.com', '全球市场行情、宏观数据与投资工具'),
  createSite('ValueCell', 'https://github.com/ValueCell-ai/valuecell', '面向金融应用的社区驱动型多智能体平台', 'https://github.com/fluidicon.png'),
  createSite('Kronos', 'https://github.com/shiyu-coder/Kronos', '面向金融市场语言的基础模型', 'https://github.com/fluidicon.png'),
  createSite('TradingAgents', 'https://github.com/TauricResearch/TradingAgents', '多智能体大语言模型金融交易框架', 'https://github.com/fluidicon.png'),
  createSite('AI Hedge Fund', 'https://github.com/virattt/ai-hedge-fund', '一个 AI 对冲基金团队', 'https://github.com/fluidicon.png'),
  createSite('大盘云图', 'https://52etf.site', '大盘云图 - A股热力图'),
  createSite('美股编年史', 'https://historyofmarket.com', '美股编年史 - 美股历史行情与重大事件回顾')
];

const brokenSiteIcons = ref<Record<string, boolean>>({});

const handleIconError = (siteUrl: string) => {
  brokenSiteIcons.value[siteUrl] = true;
};
</script>

<style scoped>
.finance-sites-page {
  display: flex;
  flex-direction: column;
}

.finance-site-link {
  display: block;
  height: 100%;
  text-decoration: none;
}

.finance-site-card {
  height: 100%;
}

.finance-site-card :deep(.ant-card-body)::before,
.finance-site-card :deep(.ant-card-body)::after {
  display: none;
}

.finance-site-card__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  border-radius: 8px;
  background: #f8fafc;
  border: 1px solid #f1f5f9;
  color: #64748b;
  font-size: 20px;
  flex-shrink: 0;
  overflow: hidden;
}

.finance-site-card__icon-image {
  width: 24px;
  height: 24px;
  object-fit: contain;
}

.finance-site-card__content {
  min-width: 0;
  flex: 1;
}

.finance-site-card__title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
  color: var(--color-text-primary);
  font-size: 17px;
  font-weight: 700;
}

.finance-site-card__jump {
  color: var(--color-text-tertiary);
  font-size: 13px;
}

.finance-site-card__desc {
  margin-bottom: 18px;
  color: var(--color-text-secondary);
  font-size: 13px;
  line-height: 1.7;
}

.finance-site-card__url {
  color: var(--color-text-tertiary);
  font-size: 12px;
  word-break: break-all;
}

</style>
