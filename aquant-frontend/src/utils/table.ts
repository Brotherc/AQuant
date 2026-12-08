import { reactive } from 'vue';

export const TABLE_PAGE_SIZE_OPTIONS = ['10', '20', '50', '100'];

export interface TablePaginationState {
  current: number;
  pageSize: number;
  total: number;
}

/**
 * 构建统一的 Ant Design Vue 表格分页配置（用于 computed 场景）
 */
export function buildTablePagination(state: TablePaginationState) {
  return {
    current: state.current,
    pageSize: state.pageSize,
    total: state.total,
    showSizeChanger: true,
    showQuickJumper: true,
    pageSizeOptions: TABLE_PAGE_SIZE_OPTIONS,
    showTotal: (total: number) => `共 ${total.toLocaleString()} 条`
  };
}

/**
 * 创建统一的响应式表格分页状态（用于 reactive 场景）
 */
export function createTablePagination(initialPageSize = 10) {
  return reactive({
    ...buildTablePagination({
      current: 1,
      pageSize: initialPageSize,
      total: 0
    })
  });
}
