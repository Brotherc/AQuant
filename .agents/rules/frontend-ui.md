---
description: AQuant 前端 UI 与交互统一规范（表格、弹窗、按钮、导航浮层与构建校验）
globs: aquant-frontend/**
---

# AQuant 前端 UI 与交互规范

修改 `aquant-frontend/` 下的组件或样式时，必须遵守以下约定；详细示例与模板见项目 Skill `.agents/skills/aquant-frontend-ui/SKILL.md`。

1. **表格统一规范**
   - **尺寸与边框**：全站 `<a-table>` 统一使用 `size="middle"`，不开启 `bordered`（只读局部历史快照对比表可使用轻量原生 `<table>`）。
   - **操作列按钮**：统一固定在右侧（`fixed: 'right'`、`align: 'center'`，并确保表格开启 `:scroll="{ x: 'max-content' }"` 或明确 `scroll.x`）；使用 `<a-space :size="8">` 包裹 `<a-button size="small" class="table-op-btn">`；删除、冲正、卖出等警示操作直接加 AntD 原生 `danger` 属性（禁止再手写 `.table-op-btn` 局部样式、`type="link"` 或 `<a class="table-text-link">`）；不可逆操作外层统一套 `<a-popconfirm>`。
   - **分页配置**：统一使用 `src/utils/table.ts` 中的 `createTablePagination`（`reactive` 场景）或 `buildTablePagination`（`computed` 场景），禁止各页面散写 `pageSizeOptions` / `showTotal`。
   - **表头与正文样式**：复用 `src/styles/antd-apple.css` 中的全局 `.ant-table-thead`（`13px / #334155 / 600`）与 `.ant-table-tbody > tr > td`（`13px / #0f172a / font-variant-numeric: tabular-nums`）样式，禁止在 `<style scoped>` 中重复覆写表头背景与字体。
   - **「股票 / 标的」列规范**：全站所有含股票/标的名称与代码的表格统一合并为单列双行，直接复用 `antd-apple.css` 全局 `.table-stock-cell`（`.table-stock-cell__name` 名称在上 `13px / 600 / #0f172a` + `.table-stock-cell__code` 代码在下 `12px / 400 / #64748b / tabular-nums`），禁止拆成「股票代码」「股票名称」两列、颠倒上下顺序或在代码外再套 `<a-tag>`。
   - **列对齐规范**：文本/名称/股票/账户/文件名/行业/时间/备注/结论列统一左对齐；所有数值列（价格、金额、现金余额、数量、持股数、市值、占比、涨跌幅、收益率、胜率、次数、估值/技术指标等）统一 `align: 'right'`；序号、批次号、状态、类型/方向/信号/可靠度/评分/本位币及操作列统一 `align: 'center'`。
   - **单元格文字层级**：全站表格正文收敛为 3 级层次——核心强调数据（股票名、现金余额、盈亏/收益率、发生金额、重仓占净值比等）使用全局 `.table-cell-strong`（`13px / 600 / #0f172a`，盈亏叠加 `.price-up/.price-down/.price-neutral`）；常规正文与普通数值（账户、文件名、同步方式、价格、数量、PE/PB/ROE/胜率等）直接沿用默认 `td`（`13px / 400 / #0f172a`）；次要辅助信息（券商代码、来源、备注、结论、费用明细）使用全局 `.table-cell-secondary`（`12px / 400 / #64748b`，时间戳用 `.time-text`），禁止在页面局部覆写 `.num-font` 字重或内联写死红绿色。
   - **空值、标签与状态统一**：表格空值统一使用单横线 `-` 并套 `.text-muted`（禁止混用 `--` 或裸黑色 `-`）；表格内所有分类/类型/方向/行业/信号标签统一使用无边框 `<a-tag :bordered="false">`；状态列（正常、已冲正、导入成功/失败等）统一使用 `<a-badge status="..." text="..." />`；金额/数量/占比统一固定小数位与千分位格式。

2. **弹窗与浮层规范**
   - **外观与交互基准**：所有 `<a-modal>` 除全局保留 `.ant-modal-mask` 毛玻璃遮罩与 `.ant-modal-header` 标题底部分割线（`antd-apple.css`）外，统一使用 Ant Design Vue 原生默认外观（圆角、内边距、按钮区、关闭图标均不自定义覆写），并统一使用 `v-model:open` / `:open`、`centered`、`destroy-on-close` 与 `:confirm-loading`；确认/取消按钮默认使用中文语言包「确定 / 取消」，非特殊业务语义不再单独覆写 `ok-text` / `cancel-text`。
   - 明细查看或复杂数据弹窗宽度使用响应式写法（如 `width="min(1240px, 92vw)"`），高度通过 `:body-style="{ maxHeight: '85vh', overflowY: 'auto' }"` 自适应内容且不溢出视口。
   - 顶部菜单及下拉浮层禁止使用脱离触发锚点的 `position: fixed` 定死坐标，避免页面滚动时浮层悬浮在原地。

3. **普通按钮规范**
   - 表格之外的主操作、次操作、文字/链接按钮统一使用 `<a-button>`（主操作加 `type="primary"`），外观与交互沿用 AntD 原生默认风格，颜色由 `App.vue` 主题 Token（`colorPrimary: '#000000'`）自动派生；禁止再手写黑底原生 `<button>`（如 `.btn-black-create`）或在全局/局部覆写 `.ant-btn-primary` / `.ant-btn-default`。

4. **表单与输入控件规范**
   - `<a-input>`、`<a-input-number>`、`<a-select>`、`<a-date-picker>` / `<a-range-picker>` 沿用 AntD 原生 `small` / `middle` / `large` 尺寸体系，颜色与悬停/聚焦态由 `antd-apple.css` 全局统一对齐系统 Slate 色系（常态 `#ffffff` 底 / `#e2e8f0` 边，悬停 `#f8fafc` 底 / `#cbd5e1` 边，聚焦 `#94a3b8` 边）；搜索框的放大镜图标统一放在左侧 `#prefix`（避免与右侧 `allow-clear` 清空按钮拥挤），图标颜色由 `antd-apple.css` 全局统一为 `#94a3b8`；文件拖拽上传统一使用 `<a-upload-dragger>`（复用全局 Slate 虚线框样式，禁止手写 `div` + 隐藏 `<input type="file">`）；禁止在全局锁死高度或在页面 `<style>` 中局部覆写 `.ant-input` / `.ant-select` / `.ant-input-number` / `.ant-picker` 外观。

5. **卡片与分段切换规范**
   - `<a-card>` 复用 `antd-apple.css` 全局轻量扁平 Slate 样式（`#ffffff` 背景、`1px solid #f1f5f9` 边框、`10px` 圆角、极轻阴影、`overflow: hidden`）；列表页主表格外框、数据概览与图表外框卡片统一使用 `<a-card>`（主表格卡片配 `:body-style="{ padding: 0 }"`），禁止在页面内重复手写 `.table-card` 或覆写 `.ant-card`。
   - 视图模式切换、图表时间/周期切换、分组分类切换等分段切换场景统一使用 AntD 原生 `<a-segmented>`（紧凑区域配 `size="small"`），禁止再手写 `.card-segmented-pill`、`.strategy-mode-tabs` 或用 `<a-radio-group>` 局部魔改胶囊样式；横向向导横幅或弹窗内多步引导流程统一使用原生 `<a-steps>`（复用 `antd-apple.css` 全局 Slate 步骤条配色），禁止手写圆圈序号与连接线。

6. **标签与状态徽标规范**
   - 行业、状态、交易类型、来源、代码编号、策略分类等标签统一使用 AntD 原生 `<a-tag>`（无边框场景加 `:bordered="false"`），配色由 `antd-apple.css` 统一对齐系统 Slate 中性色及柔和语义色（`default` / `green` / `orange` / `red` / `blue` / `purple`）；禁止在页面内重复手写 `.industry-badge`、`.status-tag`、`.type-pill`、`.meta-tag` 等自定义 `<span>` 标签样式。
   - 独立数字计数徽标与状态圆点（含带状态文案的点）统一使用 `<a-badge>`（`count` / `status="success|warning|error|default"` + `:text`），样式复用 `antd-apple.css` 全局 Slate 徽标规范，禁止手写 `.status-dot`、`.connection-status-dot` 等圆点样式。

7. **标签页（`<a-tabs>`）与抽屉（`<a-drawer>`）规范**
   - 多面板内容切换（如子表格/明细页签）统一使用 `<a-tabs>`，样式复用 `antd-apple.css` 全局 Slate 配色（未选中 `#64748b`、悬停与激活 `#0f172a`、指示条 `#0f172a`、底部分割线 `#f1f5f9`）；禁止在页面局部覆写标签页颜色，也禁止用 `.range-tabs`、`.period-tabs` 等手写标签条替代周期分段切换（周期切换统一用 `<a-segmented>`）。
   - 侧滑抽屉统一使用 `<a-drawer v-model:open="...">`（禁用已废弃的 `v-model:visible`），策略说明抽屉统一宽度 `440`，详情图表抽屉统一 `width="1200"` 并配置 `destroy-on-close`，外观复用 `antd-apple.css` 全局纯白 Slate 样式；基本面与分红页的并排分栏详情卡片（`.detail-drawer-panel`）保持无遮罩联动布局，不强行改为浮动抽屉。

8. **提示与反馈组件规范（Tooltip / Popover / Popconfirm / Alert / Empty）**
   - 所有浮层提示、气泡确认、提示条和空状态统一复用 `antd-apple.css` 全局 Slate 样式：`<a-tooltip>` 使用 `#0f172a` 深色气泡与 `6px` 圆角；`<a-popover>` / `<a-popconfirm>` 使用纯白 `#ffffff` 底、`#e2e8f0` 边、`8px` 圆角及右对齐按钮；`<a-alert>` 统一 `8px` 圆角与柔和实体底色（`info` `#f8fafc`/`#e2e8f0`、`success` `#f0fdf4`/`#bbf7d0`、`warning` `#fffbeb`/`#fde68a`、`error` `#fef2f2`/`#fecaca`）；`<a-empty>` 描述统一 `#94a3b8`。禁止在页面局部覆写这些反馈组件配色。

9. **列表（`<a-list>`）与分割线（`<a-divider>`）规范**
   - 图文列表（如文章列表）、设置/分组管理列表（如自选分组与通知设置列表）及左侧索引/导航列表（股票、板块、基金、策略中心、模型配置）统一使用 `<a-list>`（设置与侧栏列表配 `size="small"`，带外框列表加 `bordered`，无分割线侧栏列表配 `:split="false"`），样式复用 `antd-apple.css` 全局 Slate 配色（外框 `#e2e8f0`、分割线 `#f1f5f9`、标题 `#0f172a`、描述 `#64748b`）；可点击选中的左侧列表统一采用柔和终端风（常态透明无边框、悬停 `#f8fafc`、选中 `#f1f5f9` 底 + `#cbd5e1` 边），行情/板块/基金直接复用全局 `.sidebar-stock-list` / `.sidebar-stock-item`，禁止在页面内重复编写同类样式。
   - 模块间独立横向或竖向分割线统一使用 `<a-divider>` / `<a-divider type="vertical" />`（复用全局 Slate `#e2e8f0` 边线；处于 flex 紧凑布局时在局部按需覆写 `margin` / `height` 避免撑大间距），禁止再手写空 `<div class="...-divider">` 或 `<span class="...-divider">`。

10. **全局字体体系、金融语义色与双栏终端公共骨架**
    - **全局字体三变量**：统一在 `src/styles/theme.css` 定义 `--font-family-base`（中英文无衬线，含 `PingFang SC / Hiragino Sans GB / Microsoft YaHei` 回退）、`--font-family-num: var(--font-family-base)`（所有价格/金额/涨跌幅/时间及股票/基金/指数代码统一使用无衬线体 + `font-variant-numeric: tabular-nums` 等宽对齐，不出现斜杠 `0`，也不混用 `DIN Alternate`）与 `--font-family-mono`（仅用于模型 ID、接口 URL、Markdown 代码块）；`src/style.css` 与 `src/App.vue` 的 AntD `theme.token.fontFamily / fontFamilyCode` 保持完全同步，禁止在页面或组件中硬编码 `font-family` 字符串。
    - 涨跌与增减语义色（A股标准红涨/红增、绿跌/绿减、平灰）统一在 `src/styles/theme.css` 定义 `--color-up: #ef4444` / `--color-down: #10b981` / `--color-flat: #64748b`（同步 `--color-error` / `--color-success`），页面统一复用 `antd-apple.css` 全局工具类 `.price-up` / `.price-down` / `.price-neutral`（兼容 `.text-up/.text-down/.text-flat/.value-up/.value-down`）；次要弱化说明文字统一用 `.text-muted`（`#94a3b8`）；金融数字等宽对齐统一用 `.font-num`（兼容 `.num-font`），列表时间戳统一用 `.time-text`，禁止再使用旧版 `#e05454` / `#1ea55b` / `#e11d48` / `#f43f5e` 或在增减语义上写反红绿。
    - 股票/板块/基金等双栏行情终端页面直接复用 `antd-apple.css` 全局终端骨架（`.stock-terminal-layout`、`.stock-terminal-sidebar`、`.stock-terminal-main`、`.sidebar-stock-list/.sidebar-stock-item`、`.stock-main-header/.stock-main-body`、`.market-quotes-panel/.quotes-list/.quotes-item` 及顶栏 `.page-header-extra-actions/.refresh-time-text`），页面局部仅保留本页差异化微调。
    - 基本面指标与分红分析页（估值、成长、杜邦、分红）统一引入 `src/styles/indicator-analysis.css`，直接复用顶部 4 格统计卡、筛选工具栏、评分色阶/规则提示、右侧并排详情面板、分段刻度条、年度快照表及行业双条对比图样式，禁止在各页面 `<style scoped>` 中整段复制。
    - K 线/分时/净值图表的顶部工具栏（`.chart-toolbar`）、副图指标开关（`.indicator-switches/.indicator-switch`）与均线/指标图例色（`.ma-legend-bar/.ma-item.*`）统一复用 `antd-apple.css` 全局规范。

11. **构建校验**
   - 每次修改前端代码后，必须运行 `npm --prefix aquant-frontend run build`（`vue-tsc -b && vite build`）确认无类型或构建错误。
