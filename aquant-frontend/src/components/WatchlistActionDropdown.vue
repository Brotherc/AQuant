<template>
  <a-dropdown
    :open="dropdownOpen"
    :trigger="['click']"
    :placement="placement"
    @open-change="handleOpenChange"
  >
    <a-button
      :type="isInWatchlist ? 'default' : 'primary'"
      :block="block"
      :loading="actionLoading"
    >
      <template #icon>
        <check-outlined v-if="isInWatchlist" />
        <plus-outlined v-else />
      </template>
      {{ isInWatchlist ? '已自选' : '加自选' }}
      <down-outlined class="watchlist-btn-caret" />
    </a-button>

    <template #overlay>
      <a-menu :selected-keys="selectedGroupKeys">
        <a-menu-item-group :title="isInWatchlist ? '切换自选分组' : '加入自选分组'">
          <a-menu-item v-if="groupsLoading" key="__loading" disabled>
            加载中...
          </a-menu-item>
          <a-menu-item v-else-if="watchlistGroups.length === 0" key="__empty" disabled>
            暂无自选分组
          </a-menu-item>
          <a-menu-item
            v-else
            v-for="group in watchlistGroups"
            :key="group.id"
            @click="handleSelectGroup(group.id)"
          >
            <div class="watchlist-menu-item-row">
              <span class="text-truncate">{{ group.name }}</span>
              <check-outlined v-if="currentGroupIdSet.has(group.id)" />
            </div>
          </a-menu-item>
        </a-menu-item-group>
        <template v-if="isInWatchlist">
          <a-menu-divider />
          <a-menu-item key="__remove" danger @click="handleRemove">
            <template #icon><delete-outlined /></template>
            取消自选
          </a-menu-item>
        </template>
      </a-menu>
    </template>
  </a-dropdown>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue';
import { message } from 'ant-design-vue';
import {
  PlusOutlined,
  CheckOutlined,
  DownOutlined,
  DeleteOutlined
} from '@ant-design/icons-vue';
import {
  getWatchlistGroups,
  getWatchlistStocks,
  addStockToWatchlist,
  removeStockFromWatchlist,
  moveWatchlistStockToGroup,
  type WatchlistGroupVO
} from '@/api/watchlist';

interface WatchlistEntry {
  groupId: number;
  stockCode: string;
}

const props = withDefaults(
  defineProps<{
    code?: string | null;
    assetType?: 'STOCK' | 'FUND';
    block?: boolean;
    placement?: 'bottomRight' | 'bottomLeft' | 'bottom' | 'topRight' | 'topLeft' | 'top';
  }>(),
  {
    code: '',
    assetType: 'STOCK',
    block: false,
    placement: 'bottomRight'
  }
);

const emit = defineEmits<{
  (e: 'change'): void;
}>();

const isLoggedIn = () => !!localStorage.getItem('token');

const watchlistGroups = ref<WatchlistGroupVO[]>([]);
const watchlistEntryMap = ref<Map<string, WatchlistEntry[]>>(new Map());
const dropdownOpen = ref(false);
const actionLoading = ref(false);
const groupsLoading = ref(false);

const normalizeKey = (rawCode: string | undefined | null) => {
  if (!rawCode) return '';
  const trimmed = rawCode.trim();
  if (props.assetType === 'FUND') return trimmed;
  const lower = trimmed.toLowerCase();
  return lower.length > 6 ? lower.substring(lower.length - 6) : lower;
};

const fetchGroups = () =>
  props.assetType === 'FUND' ? getWatchlistGroups('FUND') : getWatchlistGroups();

const refresh = async () => {
  if (!isLoggedIn()) return;
  try {
    const res = await fetchGroups();
    if (res.data.success && res.data.data) {
      watchlistGroups.value = res.data.data;
      const entryMap = new Map<string, WatchlistEntry[]>();
      await Promise.all(
        res.data.data.map(async (group) => {
          try {
            const stockRes = await getWatchlistStocks(group.id);
            if (stockRes.data.success && stockRes.data.data) {
              stockRes.data.data.forEach((item) => {
                if (!item.stockCode) return;
                const key = normalizeKey(item.stockCode);
                const list = entryMap.get(key) || [];
                if (!list.some((entry) => entry.groupId === group.id)) {
                  list.push({ groupId: group.id, stockCode: item.stockCode });
                }
                entryMap.set(key, list);
              });
            }
          } catch {
            // 忽略单个分组查询失败
          }
        })
      );
      watchlistEntryMap.value = entryMap;
    }
  } catch (error) {
    console.error('Failed to fetch watchlist:', error);
  }
};

const currentEntries = computed<WatchlistEntry[]>(() => {
  const key = normalizeKey(props.code);
  if (!key) return [];
  return watchlistEntryMap.value.get(key) || [];
});

const currentGroupIdSet = computed(() => new Set(currentEntries.value.map((item) => item.groupId)));
const selectedGroupKeys = computed(() => currentEntries.value.map((item) => item.groupId));
const isInWatchlist = computed(() => currentEntries.value.length > 0);

const handleOpenChange = async (open: boolean) => {
  if (!open) {
    dropdownOpen.value = false;
    return;
  }
  if (!isLoggedIn()) {
    message.info('请先登录后再管理自选');
    return;
  }
  if (!props.code) return;

  dropdownOpen.value = true;
  if (watchlistGroups.value.length === 0) {
    groupsLoading.value = true;
    try {
      const res = await fetchGroups();
      if (res.data.success && res.data.data) {
        watchlistGroups.value = res.data.data;
      }
    } catch (error) {
      console.error(error);
    } finally {
      groupsLoading.value = false;
    }
  }
};

const handleSelectGroup = async (groupId: number) => {
  if (!props.code || actionLoading.value) return;

  if (currentGroupIdSet.value.has(groupId)) {
    dropdownOpen.value = false;
    return;
  }

  dropdownOpen.value = false;
  actionLoading.value = true;
  try {
    if (isInWatchlist.value) {
      const currentEntry = currentEntries.value[0];
      if (!currentEntry) return;
      const res = await moveWatchlistStockToGroup({
        stockCode: currentEntry.stockCode,
        fromGroupId: currentEntry.groupId,
        toGroupId: groupId
      });
      if (res.data.success) {
        message.success('已切换自选分组');
        await refresh();
        emit('change');
      }
    } else {
      const res = await addStockToWatchlist({
        groupId,
        stockCode: props.code
      });
      if (res.data.success) {
        message.success('已成功加入自选');
        await refresh();
        emit('change');
      }
    }
  } catch (error) {
    console.error(error);
  } finally {
    actionLoading.value = false;
  }
};

const handleRemove = async () => {
  const entries = currentEntries.value;
  if (entries.length === 0 || actionLoading.value) return;

  dropdownOpen.value = false;
  actionLoading.value = true;
  try {
    await Promise.all(
      entries.map((entry) => removeStockFromWatchlist(entry.groupId, entry.stockCode))
    );
    message.success('已取消自选');
    await refresh();
    emit('change');
  } catch (error) {
    console.error(error);
  } finally {
    actionLoading.value = false;
  }
};

onMounted(() => {
  refresh();
});

defineExpose({ refresh });
</script>
