package com.brotherc.aquant.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ExceptionEnum {

    SYS_ERROR(1000001, "系统异常"),
    SYS_CHECK_ERROR(1000002, "系统校验异常"),
    API_REQUEST_ERROR(1000003, "外部API访问异常"),
    API_DATA_NOT_FOUND(1000004, "外部API数据不存在"),

    STOCK_STRATEGY_DUAL_MA_ILLEGAL(1000101, "短期均线必须小于长期均线"),
    STOCK_STRATEGY_MACD_PARAMS_ILLEGAL(1000111, "MACD参数非法，快线周期必须小于慢线周期且各周期必须大于0"),
    STOCK_STRATEGY_GRID_PARAMS_ILLEGAL(1000112, "网格参数非法，网格比例应大于0且小于50%，网格层数应为1至50"),
    STOCK_STRATEGY_TYPE_ILLEGAL(1000115, "策略类型或回测参数非法"),
    STOCK_STRATEGY_BACKTEST_SAMPLE_INSUFFICIENT(1000116, "股票历史行情不足，无法生成回测详情"),
    STOCK_SYNC_NOT_START(1000102, "非交易日时间无需同步"),
    STOCK_REFRESH_FREQUENT(1000103, "1分钟内请勿重复刷新"),
    STOCK_INDUSTRY_BOARD_UN_EXIST(1000104, "行业板块不存在"),
    STOCK_NOT_FOUND(1000105, "股票代码不存在"),
    WATCHLIST_GROUP_NAME_DUPLICATE(1000106, "分组名称已存在"),
    WATCHLIST_GROUP_NOT_FOUND(1000107, "自选分组不存在"),
    STOCK_NOTIFICATION_PRICE_ALERT_PARAMS_ILLEGAL(1000108, "价格通知参数非法"),
    STOCK_NOTIFICATION_DUPLICATE(1000109, "相同通知已存在"),
    STOCK_NOTIFICATION_STOCK_COUNT_LIMIT(1000110, "平台通知股票数量已达上限"),
    STOCK_NOTIFICATION_GRID_PARAMS_ILLEGAL(1000113, "网格通知参数非法，网格比例应大于0且小于50%，网格层数应为1至50"),
    STOCK_NOTIFICATION_MACD_PARAMS_ILLEGAL(1000114, "MACD通知参数非法，快线周期必须小于慢线周期且各周期必须大于0"),
    FUND_NOT_FOUND(1000110, "基金代码不存在"),

    AUTH_LOGIN_FAILED(1000201, "用户名或密码错误"),
    AUTH_ACCOUNT_DISABLED(1000202, "账号已被禁用"),
    AUTH_USERNAME_EXISTS(1000203, "用户名已存在"),
    AUTH_TOKEN_INVALID(1000204, "请先登录"),
    AUTH_USER_NOT_FOUND(1000205, "用户不存在"),
    AUTH_TOKEN_EXPIRED(1000206, "登录已过期，请重新登录"),
    AUTH_EMAIL_NOT_FOUND(1000207, "该邮箱未绑定账号"),
    AUTH_RESET_CODE_INVALID(1000208, "验证码不正确"),
    AUTH_RESET_CODE_EXPIRED(1000209, "验证码已过期"),
    AUTH_RESET_CODE_SEND_TOO_FREQUENT(1000210, "验证码发送过于频繁，请稍后再试"),
    AUTH_MAIL_NOT_CONFIGURED(1000211, "邮件服务未配置"),
    AUTH_RESET_PASSWORD_SAME_AS_OLD(1000212, "新密码不能与原密码相同"),
    AUTH_RESET_CODE_SEND_FAILED(1000213, "验证码发送失败，请稍后重试"),
    AUTH_RESET_CODE_IP_RATE_LIMIT(1000214, "操作过于频繁，请稍后再试"),
    AUTH_RESET_CODE_GLOBAL_RATE_LIMIT(1000215, "系统繁忙，请稍后再试"),
    AUTH_ACCOUNT_LOCKED(1000216, "账号已被临时锁定，请 %d 分钟后再试"),
    AUTH_LOGIN_IP_RATE_LIMIT(1000217, "登录请求过于频繁，请稍后再试"),

    ARTICLE_NOT_FOUND(1000301, "文章不存在"),
    ARTICLE_ACCESS_DENIED(1000302, "无权访问该文章"),
    ARTICLE_TITLE_EMPTY(1000303, "文章标题不能为空"),
    ARTICLE_TITLE_TOO_LONG(1000304, "文章标题不能超过200字符"),
    ARTICLE_CONTENT_EMPTY(1000305, "文章内容不能为空"),
    ARTICLE_CONTENT_TOO_LONG(1000306, "文章内容不能超过50000字符"),
    ARTICLE_INVALID_VISIBILITY(1000307, "无效的可见性设置，只能是public或private"),
    ARTICLE_UPDATE_DENIED(1000308, "只有作者可以修改文章"),
    ARTICLE_DELETE_DENIED(1000309, "只有作者可以删除文章"),
    ARTICLE_AUTH_REQUIRED(1000310, "该操作需要登录"),

    PORTFOLIO_NOT_FOUND(1000401, "投资组合不存在"),
    PORTFOLIO_NAME_DUPLICATE(1000402, "投资组合名称已存在"),
    PORTFOLIO_ACCOUNT_NOT_FOUND(1000403, "券商账户不存在"),
    PORTFOLIO_ACCOUNT_DUPLICATE(1000404, "当前组合下已存在相同券商与账户类型的账户"),
    PORTFOLIO_TRADE_PARAMS_ILLEGAL(1000405, "交易流水参数不完整"),
    PORTFOLIO_POSITION_INSUFFICIENT(1000406, "卖出或转出数量超过当前持仓"),
    PORTFOLIO_CURRENCY_UNSUPPORTED(1000407, "暂不支持该币种的组合汇总"),
    PORTFOLIO_IMPORT_FILE_INVALID(1000408, "交易文件格式或内容不正确"),
    PORTFOLIO_IMPORT_FILE_DUPLICATE(1000409, "该交易文件已经成功导入"),
    PORTFOLIO_DEFAULT_DELETE_FORBIDDEN(1000410, "默认组合不允许删除，请先将其他组合设为默认"),

    MODEL_PROVIDER_NOT_FOUND(1000501, "模型供应商不存在"),
    MODEL_PROVIDER_NAME_DUPLICATE(1000502, "供应商名称已存在"),
    MODEL_CONFIG_NOT_FOUND(1000503, "模型不存在"),
    MODEL_CONFIG_DUPLICATE(1000504, "该供应商下的模型标识已存在"),
    MODEL_BASE_URL_INVALID(1000506, "%s"),
    MODEL_CREDENTIAL_KEY_INVALID(1000507, "%s"),
    MODEL_PROVIDER_REQUEST_FAILED(1000508, "获取供应商模型列表失败：%s"),
    MODEL_INTERNAL_ACCESS_DENIED(1000509, "无权访问内部模型配置接口"),
    MODEL_BUILTIN_PROVIDER_IMMUTABLE(1000510, "%s"),
    MODEL_PROVIDER_API_KEY_REQUIRED(1000511, "请先配置供应商的 API 密钥");

    /**
     * 应用(1~2位)、服务(2位)、模块(2位)、异常(2位)
     */
    private final Integer code;

    /**
     * 异常提示信息
     */
    private final String msg;

    public BusinessException toException() {
        return new BusinessException(this);
    }

    public BusinessException toException(Throwable cause) {
        return new BusinessException(this, cause);
    }

    /**
     * 使用格式化后的消息构造异常（用于 msg 是模板的场景，如 "%d 分钟"）
     */
    public BusinessException toFormattedException(Object... args) {
        return new BusinessException(this, String.format(this.msg, args));
    }

}
