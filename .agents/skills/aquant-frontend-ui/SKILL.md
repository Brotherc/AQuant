---
name: aquant-frontend-ui
description: AQuant 前端样式与交互统一规范，覆盖表格、操作列按钮、分页、弹窗、导入引导及样式复用指南。在新增或重构 aquant-frontend 页面、表格、弹窗或样式时使用。
---

# AQuant 前端样式与交互规范

本技能沉淀了 `aquant-frontend`（Vue 3 + TypeScript + Ant Design Vue 4.x）的统一视觉与交互标准。

## 1. 全局样式入口与主题

- 全局样式在 `aquant-frontend/src/main.ts` 按顺序引入：`./style.css` -> `./styles/theme.css` -> `./styles/antd-apple.css`。
- `aquant-frontend/src/App.vue` 通过 `<a-config-provider>` 配置中文语言包与主题 Token（`colorPrimary: '#000000'`、`fontFamily`、`fontFamilyCode`），与 `src/styles/theme.css` 字体变量完全同步。
- **全局字体体系**：在 `src/styles/theme.css` 统一维护三变量——`--font-family-base`（中英文系统无衬线栈，含 `PingFang SC / Hiragino Sans GB / Microsoft YaHei` 回退）、`--font-family-num: var(--font-family-base)`（所有金额/价格/涨跌幅/时间戳及股票/基金/指数代码统一无衬线 + `font-variant-numeric: tabular-nums` 等宽数字对齐，避免斜杠 `0` 且禁止手写 `'DIN Alternate'`）与 `--font-family-mono`（仅用于模型 ID、连接 URL 与代码块）；禁止在组件或样式中硬编码 `font-family` 字符串。
- **全局交互色梯度**：表格行、下拉选项（Select / Dropdown）、分页按钮、菜单项、开关等组件的鼠标悬停背景统一使用 `#f8fafc`（配合边框 `#cbd5e1`），选中/表头底色使用 `#f1f5f9`。
- **金融语义色与数字排版工具类**：`src/styles/theme.css` 统一维护 `--color-up: #ef4444`（涨/增）、`--color-down: #10b981`（跌/减）、`--color-flat: #64748b`（平，同步 `--color-error` / `--color-success`），`src/styles/antd-apple.css` 提供对应工具类 `.price-up` / `.price-down` / `.price-neutral`（兼容 `.text-up/.text-down/.text-flat/.value-up/.value-down`）、弱化文字 `.text-muted`（`#94a3b8`）、金融数字等宽排版 `.font-num`（`var(--font-family-num)` + `tabular-nums`，兼容 `.num-font`）及时间戳 `.time-text`，各页面直接复用，禁止再混用旧色值 `#e05454` / `#1ea55b` / `#e11d48` / `#f43f5e` 或在涨跌/增减场景写反红绿。
- **新增全局控件规范优先沉淀到 `src/styles/antd-apple.css`**（含图表工具栏 `.chart-toolbar` 与均线/副图指标图例色 `.ma-legend-bar/.ma-item.*`）；基本面指标与分红分析页（估值/成长/杜邦/分红）的共享模块样式统一沉淀在 `src/styles/indicator-analysis.css` 并按页引入。

## 2. 表格（`<a-table>`）规范

### 2.1 尺寸与边框
- **全站 `<a-table>`（主列表、弹窗内、卡片/面板内子表）**：统一 `size="middle"`，不传 `bordered`。
- **例外**：指标与分红详情抽屉中的紧凑只读横向对比表（`annual-snapshot-table`、`dividend-history-table`）允许保留轻量原生 `<table>`。

### 2.2 操作列按钮（强制统一）
操作列统一**固定在右侧**（`fixed: 'right', align: 'center'`，并配合表格 `:scroll="{ x: 'max-content' }"` 或明确 `scroll.x` 宽度），按钮样式已在 `src/styles/antd-apple.css` 通过 `.ant-table .ant-btn.table-op-btn` 限定在表格内部，不影响表格外的普通 `<a-button>`：
- **按钮间距**：统一 `<a-space :size="8">`。
- **常规操作**（查看、编辑、测试、买入、行情、回测详情等）：
  ```html
  <a-button size="small" class="table-op-btn" @click="handleAction(record)">编辑</a-button>
  ```
- **危险 / 卖出 / 冲正操作**：直接使用 AntD 原生 `danger` 属性（全局 CSS 已适配柔和浅红边框 `#fecaca` / `#ef4444` 及禁用灰态）：
  ```html
  <a-popconfirm title="确定要删除吗？" ok-text="删除" cancel-text="取消" ok-type="danger" @confirm="handleDelete(record.id)">
    <a-button size="small" danger class="table-op-btn">删除</a-button>
  </a-popconfirm>
  ```
- **禁止**：不要在组件 `<style scoped>` 中重复定义 `.table-op-btn`、`.action-btn-group`、`.op-*`，也不要在表格操作列使用 `<a-button type="link">` 或 `<a class="table-text-link">`。

### 2.3 分页配置
统一调用 `aquant-frontend/src/utils/table.ts`：
- `reactive` 状态场景：`const pagination = createTablePagination(10);`（或 `20`）
- `computed` / props 受控场景：
  ```ts
  const pagination = computed(() =>
    buildTablePagination({
      current: props.current,
      pageSize: props.pageSize,
      total: props.total
    })
  );
  ```
- 统一选项：`pageSizeOptions: ['10', '20', '50', '100']`，`showSizeChanger: true`，`showQuickJumper: true`，`showTotal: (total) => \`共 \${total.toLocaleString()} 条\``。

### 2.4 表头、内边距、选中行、行悬停与滚动
- 表头样式（`#f1f5f9` 背景、`#e2e8f0` 下边框、`#334155` 文字、`13px` / `600`）、正文单元格样式（`13px`、`#0f172a` 主字色、默认开启 `font-variant-numeric: tabular-nums`、内边距 `12px 14px`、底边框 `1px solid #f1f5f9`）、表格分页器间距（`margin: 16px 0 0 0`）、外层容器 `.table-body-wrap`（`padding: 0 16px 16px 16px`）、表格行悬停及默认选中行类 `.selected-row` 背景（`#f8fafc`）已由 `src/styles/antd-apple.css` 全局统一，不要在页面组件中重复编写 `:deep(.xxx-table .ant-table-thead > tr > th)`、局部 `td { padding / border-bottom }`、局部 `tr:hover > td`、局部 `.table-body-wrap` 或各自另起选中行类名。
- **固定高度面板内的弹性占高**：当表格需要撑满右侧固定高度面板或 Tab 容器剩余空间并让空状态垂直居中时，直接给 `<a-table>` 或其外层容器添加全局工具类 `class="table-flex-fill"`，禁止再手写多层 `:deep(.ant-table-wrapper / .ant-spin-container / .ant-table-container)` `flex: 1` 穿透样式。
- **可整行点击的表格**：如“左表右详情”列表中整行支持点击时，直接给 `<a-table>` 添加全局工具类 `class="table-clickable-rows"`，不再在页面局部手写 `cursor: pointer`。
- **横向滚动**：全局已通过 `.ant-table-content { overflow-x: auto; }` 兜底防止普通表格横向撑破容器；凡使用 `fixed: 'right'` / `fixed: 'left'` 固定列时，仍必须显式设置 `:scroll="{ x: 'max-content' }"`（或明确像素宽度）以激活 AntD 固定列逻辑。
- **「股票 / 标的」列统一**：全站表格中凡展示股票/标的名称与代码，统一合并为单列双行并复用 `src/styles/antd-apple.css` 全局 `.table-stock-cell`（名称在上 `.table-stock-cell__name` `13px / 600 / #0f172a`、代码在下 `.table-stock-cell__code` `12px / 400 / #64748b / tabular-nums`），禁止拆成「股票代码」「股票名称」两列、代码在上名称在下或在表格代码外再包裹 `<a-tag>`。
- **列对齐统一**：文本类（股票/标的、账户、券商、文件名、行业、时间、备注、结论）左对齐；一切数值类（价格、金额、现金余额、数量、持股数、市值、占净值比、涨跌幅、收益率、胜率、交易次数、显著性、动量/MACD/基本面指标）强制 `align: 'right'`；短标签与状态类（序号、批次号、状态、连通性、类型/信号/可靠度/评分/仓位层级/本位币）及操作列强制 `align: 'center'`。
- **单元格文字层级**：统一收敛为 3 个清晰层级——① **强调主数据**（`.table-cell-strong`：`13px / 600 / #0f172a`，盈亏/收益率叠加 `.price-up/.price-down/.price-neutral`）；② **常规正文与普通数值**（直接沿用全局 `td` 默认 `13px / 400 / #0f172a`，不再在局部给 `.num-font` 或 `.metric-value` 加粗）；③ **次要辅助信息**（`.table-cell-secondary`：`12px / 400 / #64748b`，时间戳用 `.time-text`；空值占位符用 `.text-muted` `#94a3b8`）。禁止在表格单元格内联 `style` 写死字重或涨跌颜色。
- **空值、标签与状态规范**：表格空值统一展示单横线 `-` 并套 `.text-muted`（不再混用 `--`）；表格内所有业务分类/类型/方向/行业/信号标签统一加 `:bordered="false"`；状态列（正常/已冲正/导入成功/失败）统一使用 `<a-badge status="..." text="..." />`；金额/市值/持股数/占比统一规范千分位与 2 位小数格式。

## 3. 弹窗与交互规范

### 3.1 弹窗基础外观与通用属性（强制统一）
- **样式原则**：除 `src/styles/antd-apple.css` 中保留的 `.ant-modal-mask` 毛玻璃遮罩与 `.ant-modal-header` 标题底部分割线外，全站 `<a-modal>` 与确认框默认使用 Ant Design Vue 原生样式，禁止在全局或页面 `<style>` 中自定义 `.ant-modal-content`、`.ant-modal-header`、`.ant-modal-title`、`.ant-modal-body`、`.ant-modal-footer`、`.ant-modal-close` 等外观（仅允许在必要时控制 `width`、`max-height`、`overflow-y`、`flex` 等尺寸/滚动布局）。
- **通用属性与文案**：所有 `<a-modal>` 统一使用 `v-model:open`（或 `:open`）、`centered`、`destroy-on-close` 与 `:confirm-loading`（避免再混用 `visible`、`destroyOnClose`、`confirmLoading`）；确认/取消按钮默认使用 AntD 中文语言包提供的「确定 / 取消」，非特殊语义场景不再单独写 `ok-text` / `cancel-text`。

### 3.2 明细查看弹窗
参考 `aquant-frontend/src/views/portfolio/components/ImportBatchDetailModal.vue`：
- 启用 `centered`、`destroy-on-close`、`:footer="null"`（纯查看场景）。
- 宽度使用响应式：`width="min(1240px, 92vw)"`。
- 高度自适应内容且限制上限：`:body-style="{ maxHeight: '85vh', overflowY: 'auto' }"`。
- 仅在必要时展示标题与错误提示条，避免堆砌冗余摘要卡片。

### 3.3 导入引导、步骤条与拖拽上传交互
参考 `aquant-frontend/src/views/portfolio/components/ImportUploadSection.vue` 与 `PortfolioStepBanner.vue`：
- **流程步骤条（`<a-steps>`）**：横向引导横幅或弹窗内垂直流程步骤统一使用 Ant Design Vue 原生 `<a-steps>`（弹窗内紧凑布局加 `direction="vertical" size="small"`），样式复用 `antd-apple.css` 全局 Slate 步骤条规范（当前步 `#0f172a` 深底高亮、已完成步 `#f1f5f9` 浅底 + `#cbd5e1` 边与连接线、待处理步 `#f8fafc` 底 + `#e2e8f0` 边），禁止再手写圆圈序号与连接线 `div`。
- **文件拖拽上传（`<a-upload-dragger>`）**：统一使用原生 `<a-upload-dragger>`（配合 `:show-upload-list="false"` 与 `:before-upload` 返回 `false` 接管文件处理），样式复用 `antd-apple.css` 全局 Slate 虚线上传框规范（`#f8fafc` 底 / `#e2e8f0` 虚线边，悬停或拖入时 `#f1f5f9` 底 / `#94a3b8` 边），禁止手写 `div` + 隐藏 `<input type="file">`。
- 当系统已直接支持某券商的原始导出文件（如 `CMS`、`EM`/`EASTMONEY`）时，隐藏「下载模板」按钮并引导用户直接上传原始文件，减少手动整理出错率。

### 3.4 浮层与菜单定位
- 顶部导航二级菜单及类似弹出层，必须跟随触发容器正常定位或随滚动收起，禁止使用脱离锚点的 `position: fixed` 导致页面滚动时浮层定在原地。

## 4. 普通按钮与操作栏规范（表格外）
- **样式原则**：表格之外的普通 `<a-button>`（`primary` / `default` / `text` / `link` / `danger`）沿用 Ant Design Vue 原生尺寸、圆角与布局结构，仅对齐系统配色：主按钮通过 `src/App.vue` 的 `colorPrimary: '#000000'` 派生，默认按钮与文本按钮（非危险态）在 `antd-apple.css` 中统一对齐 Slate 色系（`default` 常态 `#ffffff` 底 / `#e2e8f0` 边 / `#0f172a` 字；`text` 常态透明底 / `#64748b` 字；两者悬停均为 `#f8fafc` 底 / `#0f172a` 字），不在页面中局部覆写 `.ant-btn-*`。
- **组件使用**：新增、查询、导入、提交等主操作统一使用 `<a-button type="primary">`（配合 `#icon` 插槽），重置/下载模板等次操作使用默认 `<a-button>`，禁止再手写 `.btn-black-*`、`.btn-create-*` 等原生 `<button>` 替代。

## 5. 表单与输入控件规范
- **尺寸与结构**：`<a-input>`、`<a-input-number>`、`<a-select>`、`<a-date-picker>` / `<a-range-picker>` 沿用 Ant Design Vue 原生尺寸（`small` / 默认 `middle` / `large`）、内边距与前缀/后缀间距，不在全局或页面中强行锁死 `height: 32px !important`。
- **配色与图标统一**：`src/styles/antd-apple.css` 统一对齐输入框/数字框/选择器/日期选择器的常态（`#ffffff` 底 / `#e2e8f0` 边）、悬停态（`#f8fafc` 底 / `#cbd5e1` 边）、聚焦态（`#94a3b8` 边 + 柔和聚焦环）及前缀/后缀装饰图标色（`#94a3b8`），下拉菜单保持 `#f8fafc` 悬停与 `#f1f5f9` 选中。搜索框放大镜图标统一放在左侧 `#prefix`（不放在 `#suffix`，避免与右侧 `allow-clear` 清空按钮冲突）。禁止在页面组件中局部重写 `.ant-input*`、`.ant-select*`、`.ant-input-number*` 或 `.ant-picker*` 外观。

## 6. 卡片容器与分段切换规范
- **卡片容器（`<a-card>`）**：全局 `src/styles/antd-apple.css` 已将 `.ant-card` 统一为轻量扁平 Slate 风格（白底、`1px solid #f1f5f9` 边框、`10px` 圆角、轻微阴影、`overflow: hidden`，`hoverable` 时加深阴影与边框 `#cbd5e1`）。主表格外框卡片统一使用 `<a-card :body-style="{ padding: 0 }">`，数据/图表卡片同样优先使用 `<a-card>`，不再手写重复的 `.table-card` 等局部卡片外框；若 `:body-style` 设为 `display: flex` 且带 `gap`，需在局部清除 `.ant-card-body::before/after` 避免左侧产生多余间距。
- **分段切换（`<a-segmented>`）**：所有视图切换、图表周期切换（如日K/周K/1月/1年）、模式切换（实时信号/历史回测）及分类切换，统一使用 Ant Design Vue 原生 `<a-segmented>`（图表/顶栏等紧凑区域使用 `size="small"`），全局 `antd-apple.css` 已统一配置为柔和圆角（外框 `8px` / 滑块 `6px`）与 Slate 配色（`#f1f5f9` 底槽 + `#ffffff` 滑块 + `#0f172a` 选中文字），禁止再手写 `.card-segmented-pill`、`.strategy-mode-tabs`、`.provider-tabs` 或用 `<a-radio-button>` 局部模拟胶囊样式。

## 7. 标签（`<a-tag>`）与状态徽标（`<a-badge>`）规范
- **统一使用 `<a-tag>`**：行业标签、状态标签、交易类型、数据来源、模型/代码编号、策略分类等标签统一使用 `<a-tag>`，需要无边框柔和底色时直接传 `:bordered="false"`（支持 `.ant-tag-borderless`），不再手写 `.industry-badge`、`.status-tag`、`.type-pill`、`.account-type-tag`、`.board-badge`、`.source-badge`、`.plan-status-badge`、`.meta-tag`、`.div-badge` 等自定义 `<span>` 标签。
- **统一使用 `<a-badge>`**：独立数字计数徽标与状态圆点（如模型数量、API 密钥配置状态、导入批次状态点）统一使用 `<a-badge>`（`count` 或 `status="success|warning|error|default"` + `:text`），复用 `antd-apple.css` 全局 Slate 中性计数底色（`#f1f5f9` 底 / `#64748b` 字）及语义圆点配色，不再手写 `.status-dot`、`.connection-status-dot`。
- **配色统一**：`antd-apple.css` 已统一 `.ant-tag` 为 `6px` 圆角、`12px` 字号与 Slate 中性色（`#f8fafc` 底 / `#e2e8f0` 边 / `#475569` 字，无边框态 `#f1f5f9` 底），并对齐 `green`/`success`、`orange`/`warning`、`red`/`error`、`blue`/`processing`、`purple` 预设色及交易信号标签 `.signal-tag-buy/sell/hold`。

## 8. 标签页（`<a-tabs>`）规范
- **使用场景与样式**：承载多个独立子面板（如不同数据表、明细页签）切换时统一使用 `<a-tabs>`，`antd-apple.css` 已统一其 Slate 配色（底部分割线 `#f1f5f9`、未选中 `#64748b`、悬停/选中 `#0f172a`、指示条 `#0f172a`）；页面局部仅允许按需调整 flex 高度撑满，禁止局部覆写颜色。
- **与 `<a-segmented>` 区分**：轻量视图/时间周期/模式切换（如日K/周K、近1月/近1年）统一使用 `<a-segmented size="small">`，禁止手写 `.range-tabs`、`.period-tabs`。

## 9. 抽屉（`<a-drawer>`）规范
- **统一属性与宽度**：统一使用 `v-model:open` 控制显隐（禁止使用已废弃的 `v-model:visible`）；右侧说明类抽屉统一 `width="440"`，K 线行情等大型展示抽屉统一 `width="1200"` 并配 `destroy-on-close`。
- **全局 Slate 样式**：`antd-apple.css` 已将 `.ant-drawer-content`、`.ant-drawer-header` 与 `.ant-drawer-body` 统一为 `#ffffff` 纯白底色、`1px solid #f1f5f9` 顶部分割线及 Slate 标题/关闭按钮，禁止在页面内局部覆写 `.ant-drawer-*` 颜色。
- **并排详情分栏区分**：基本面指标与分红页右侧的 `.detail-drawer-panel` 属于无遮罩并排分栏详情卡片，保留其 `<CloseOutlined />` 关闭按钮与分栏联动结构即可。

## 10. 提示与反馈组件规范（Tooltip / Popover / Popconfirm / Alert / Empty）
- **统一复用全局 Slate 样式**：`antd-apple.css` 已统一 `<a-tooltip>`（`#0f172a` 底、`6px` 圆角、`12px` 字号）、`<a-popover>` / `<a-popconfirm>`（纯白 `#ffffff` 底、`#e2e8f0` 边、`8px` 圆角、按钮右对齐）、`<a-alert>`（`8px` 圆角，对齐 `#f8fafc` / `#f0fdf4` / `#fffbeb` / `#fef2f2` 柔和实体色板）和 `<a-empty>`（`#94a3b8` 描述文字），页面内不再局部覆写 `.ant-tooltip-*`、`.ant-popover-*`、`.ant-popconfirm-*`、`.ant-alert-*` 或 `.ant-empty-*`。

## 11. 列表（`<a-list>`）与分割线（`<a-divider>`）规范
- **列表适用场景与配置**：图文信息列表（如文章列表）、带操作项的设置/分组管理列表及左侧索引/导航列表（股票、板块、基金、策略中心、模型配置）统一使用 `<a-list>`（设置列表配 `bordered size="small"`，无分割线侧栏列表配 `:split="false" size="small"`），配色复用 `antd-apple.css` 全局 Slate 风格（外框 `#e2e8f0`、底部分割线 `#f1f5f9`、标题 `#0f172a`、描述 `#64748b`）。
- **侧栏选中态与双栏终端骨架规范**：可点击选中的左侧列表统一采用柔和终端风（常态透明底与透明边框、悬停 `#f8fafc`、选中 `#f1f5f9` 底 + `#cbd5e1` 浅灰蓝边框）；行情/板块/基金/行业详情页的双栏终端骨架（`.stock-terminal-layout`、`.stock-terminal-sidebar`、`.stock-terminal-main`、`.sidebar-stock-list/.sidebar-stock-item` 及内部 `.stock-rank/.stock-meta/.stock-name/.stock-code/.stock-change`）、主看板头部与右侧盘口键值面板（`.stock-main-header`、`.stock-main-body`、`.market-quotes-panel`、`.quotes-list/.quotes-item`）以及顶栏刷新区（`.page-header-extra-actions/.refresh-time-text`）均已沉淀至 `antd-apple.css`，页面局部仅按需写特化微调，不再在页面内整段复制。
- **分割线统一（`<a-divider>`）**：独立的横向分割线或工具栏/多栏卡片竖向分隔线统一使用 `<a-divider>` / `<a-divider type="vertical" />`（复用 `antd-apple.css` 全局 `#e2e8f0` 配色；紧凑区域或 flex 布局内按需调整局部 `margin` / `height`），禁止手写 `width: 1px` / `height: 1px` 的空 `<div>` 或 `<span>`。

## 12. 交付自检清单

1. `<a-table>` 是否统一使用 `size="middle"` 且未多余加 `bordered`？
2. 表格操作列是否统一使用 `<a-space :size="8">` + `<a-button size="small" class="table-op-btn">`（危险操作加 `danger`）？
3. 分页是否复用了 `@/utils/table` 中的 `createTablePagination` / `buildTablePagination`？
4. 是否清理了组件内重复的 `.table-op-btn`、`.table-text-link`、`.ant-table-thead` 样式及自定义的 `.ant-modal-*` 外观覆写？
5. 所有 `<a-modal>` 是否已配置 `centered` 与 `destroy-on-close`？
6. 是否已运行 `npm --prefix aquant-frontend run build` 且通过 `vue-tsc -b && vite build`？
