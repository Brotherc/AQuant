package com.brotherc.aquant.portfolio.service;

import com.brotherc.aquant.common.exception.BusinessException;
import com.brotherc.aquant.common.exception.ExceptionEnum;
import com.brotherc.aquant.common.constant.PortfolioDiagnosisConstant;
import com.brotherc.aquant.common.utils.DigestUtils;
import com.brotherc.aquant.sync.entity.StockSync;
import com.brotherc.aquant.common.utils.StockUtils;
import com.brotherc.aquant.common.utils.UserContext;
import com.brotherc.aquant.fund.entity.StockFundNetValue;
import com.brotherc.aquant.fund.repository.StockFundNetValueRepository;
import com.brotherc.aquant.portfolio.entity.*;
import com.brotherc.aquant.portfolio.model.vo.*;
import com.brotherc.aquant.portfolio.model.vo.BrokerPositionSnapshotVO.BrokerPositionItemVO;
import com.brotherc.aquant.portfolio.repository.*;
import com.brotherc.aquant.stock.entity.StockQuote;
import com.brotherc.aquant.stock.entity.StockQuoteHistory;
import com.brotherc.aquant.stock.repository.StockQuoteHistoryRepository;
import com.brotherc.aquant.stock.repository.StockQuoteRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserPortfolioService {

    private static final Set<String> ASSET_TYPES = Set.of("STOCK", "ETF", "FUND", "BOND", "CASH");
    private static final Set<String> POSITION_IN_TYPES = Set.of("BUY", "SUBSCRIBE", "POSITION_INIT", "TRANSFER_IN", "DIVIDEND_SHARE");
    private static final Set<String> POSITION_OUT_TYPES = Set.of("SELL", "REDEEM", "TRANSFER_OUT");
    /** 券商持仓代码的 ETF 前缀（与导入适配器口径一致） */
    private static final Set<String> BROKER_ETF_PREFIXES = Set.of("15", "16", "50", "51", "52", "53", "56", "58");
    private static final Set<String> AMOUNT_ONLY_TYPES = Set.of(
            "DIVIDEND_CASH", "FEE", "TAX", "INTEREST", "CASH_DEPOSIT", "CASH_WITHDRAW"
    );

    private final UserPortfolioRepository portfolioRepository;
    private final UserBrokerAccountRepository accountRepository;
    private final UserPortfolioImportBatchRepository importBatchRepository;
    private final UserPortfolioTradeRepository tradeRepository;
    private final UserPortfolioPositionRepository positionRepository;
    private final UserPortfolioCashRepository cashRepository;
    private final UserPortfolioAccountSnapshotRepository accountSnapshotRepository;
    private final StockQuoteRepository stockQuoteRepository;
    private final StockQuoteHistoryRepository stockQuoteHistoryRepository;
    private final StockFundNetValueRepository fundNetValueRepository;
    private final com.brotherc.aquant.sync.repository.StockSyncRepository stockSyncRepository;
    private final ObjectMapper objectMapper;

    @Transactional(rollbackFor = Exception.class)
    public List<UserPortfolioVO> getPortfolios() {
        Long userId = UserContext.requireCurrentUserId();
        List<UserPortfolio> portfolios = portfolioRepository
                .findAllByUserIdAndDeletedFalseOrderByDefaultPortfolioDescCreateTimeAsc(userId);
        if (portfolios.isEmpty()) {
            UserPortfolio portfolio = new UserPortfolio();
            portfolio.setUserId(userId);
            portfolio.setName("默认组合");
            portfolio.setDefaultPortfolio(true);
            portfolios = List.of(portfolioRepository.save(portfolio));
        }
        List<Long> portfolioIds = portfolios.stream().map(UserPortfolio::getId).toList();
        Map<Long, Long> accountCount = accountRepository
                .findAllByPortfolioIdInAndUserIdAndDeletedFalse(portfolioIds, userId).stream()
                .collect(Collectors.groupingBy(UserBrokerAccount::getPortfolioId, Collectors.counting()));
        return portfolios.stream().map(portfolio -> UserPortfolioVO.from(portfolio,
                accountCount.getOrDefault(portfolio.getId(), 0L).intValue())).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public UserPortfolioVO savePortfolio(PortfolioSaveReqVO reqVO) {
        Long userId = UserContext.requireCurrentUserId();
        String name = reqVO.getName().trim();
        UserPortfolio portfolio;
        if (reqVO.getId() == null) {
            if (portfolioRepository.existsByUserIdAndNameAndDeletedFalse(userId, name)) {
                throw ExceptionEnum.PORTFOLIO_NAME_DUPLICATE.toException();
            }
            portfolio = new UserPortfolio();
            portfolio.setUserId(userId);
            portfolio.setBaseCurrency(StringUtils.defaultIfBlank(reqVO.getBaseCurrency(), "CNY").toUpperCase());
            if (portfolioRepository.findAllByUserIdAndDeletedFalseOrderByDefaultPortfolioDescCreateTimeAsc(userId).isEmpty()) {
                portfolio.setDefaultPortfolio(true);
            }
        } else {
            portfolio = getPortfolio(reqVO.getId(), userId);
            if (!name.equals(portfolio.getName())
                    && portfolioRepository.existsByUserIdAndNameAndDeletedFalse(userId, name)) {
                throw ExceptionEnum.PORTFOLIO_NAME_DUPLICATE.toException();
            }
            String reqCurrency = StringUtils.trimToNull(reqVO.getBaseCurrency());
            String existingCurrency = StringUtils.defaultIfBlank(portfolio.getBaseCurrency(), "CNY").toUpperCase();
            if (reqCurrency != null && !existingCurrency.equalsIgnoreCase(reqCurrency)) {
                throw new BusinessException(ExceptionEnum.SYS_CHECK_ERROR, "组合创建后不支持修改本位币");
            }
        }
        portfolio.setName(name);
        portfolio.setBenchmarkCode(StringUtils.trimToNull(reqVO.getBenchmarkCode()));
        if (Boolean.TRUE.equals(reqVO.getDefaultPortfolio())) {
            portfolio.setDefaultPortfolio(true);
        } else if (!Boolean.TRUE.equals(portfolio.getDefaultPortfolio())) {
            portfolio.setDefaultPortfolio(false);
        }
        if (portfolio.getDefaultPortfolio()) {
            for (UserPortfolio item : portfolioRepository
                    .findAllByUserIdAndDeletedFalseOrderByDefaultPortfolioDescCreateTimeAsc(userId)) {
                if (!Objects.equals(item.getId(), portfolio.getId()) && Boolean.TRUE.equals(item.getDefaultPortfolio())) {
                    item.setDefaultPortfolio(false);
                    portfolioRepository.save(item);
                }
            }
        }
        UserPortfolio savedPortfolio = portfolioRepository.save(portfolio);
        int accountCount = Math.toIntExact(accountRepository
                .countByPortfolioIdAndUserIdAndDeletedFalse(savedPortfolio.getId(), userId));
        return UserPortfolioVO.from(savedPortfolio, accountCount);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deletePortfolio(Long portfolioId) {
        Long userId = UserContext.requireCurrentUserId();
        UserPortfolio portfolio = getPortfolio(portfolioId, userId);
        if (Boolean.TRUE.equals(portfolio.getDefaultPortfolio())) {
            throw new BusinessException(ExceptionEnum.SYS_CHECK_ERROR, "默认组合不允许删除，请先将其他组合设为默认");
        }
        List<UserBrokerAccount> accounts = accountRepository
                .findAllByPortfolioIdAndUserIdAndDeletedFalseOrderByCreateTimeAsc(portfolioId, userId);
        for (UserBrokerAccount account : accounts) {
            deleteAccount(account.getId());
        }
        portfolioRepository.delete(portfolio);
    }

    public List<BrokerAccountVO> getAccounts(Long portfolioId) {
        Long userId = UserContext.requireCurrentUserId();
        getPortfolio(portfolioId, userId);
        return accountRepository.findAllByPortfolioIdAndUserIdAndDeletedFalseOrderByCreateTimeAsc(portfolioId, userId)
                .stream().map(BrokerAccountVO::from).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public BrokerAccountVO saveAccount(BrokerAccountSaveReqVO reqVO) {
        Long userId = UserContext.requireCurrentUserId();
        getPortfolio(reqVO.getPortfolioId(), userId);
        UserBrokerAccount account;
        String previousBrokerCode = null;
        String previousAccountHash = null;
        if (reqVO.getId() == null) {
            account = new UserBrokerAccount();
            account.setUserId(userId);
        } else {
            account = getAccount(reqVO.getId(), userId);
            previousBrokerCode = account.getBrokerCode();
            previousAccountHash = account.getAccountNoHash();
        }
        account.setPortfolioId(reqVO.getPortfolioId());
        account.setAccountName(reqVO.getAccountName().trim());
        account.setBrokerCode(reqVO.getBrokerCode().trim().toUpperCase());
        account.setBrokerName(StringUtils.trimToNull(reqVO.getBrokerName()));
        account.setAccountType(StringUtils.defaultIfBlank(reqVO.getAccountType(), "SECURITIES").toUpperCase());
        account.setSyncMode(StringUtils.defaultIfBlank(reqVO.getSyncMode(), "MANUAL").toUpperCase());
        validatePortfolioAccountUnique(userId, account);
        if (previousAccountHash != null && !account.getBrokerCode().equals(previousBrokerCode)
                && StringUtils.isBlank(reqVO.getAccountNo())) {
            throw new BusinessException(ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL,
                    "修改券商时需要重新输入券商账号");
        }
        if (StringUtils.isNotBlank(reqVO.getAccountNo())) {
            String accountNo = reqVO.getAccountNo().replaceAll("\\s+", "");
            String accountHash = DigestUtils.sha256((userId + "|" + account.getBrokerCode() + "|" + accountNo)
                    .getBytes(StandardCharsets.UTF_8));
            if ((!accountHash.equals(previousAccountHash) || !account.getBrokerCode().equals(previousBrokerCode))
                    && accountRepository.existsByUserIdAndBrokerCodeAndAccountNoHashAndDeletedFalse(
                    userId, account.getBrokerCode(), accountHash)) {
                throw ExceptionEnum.PORTFOLIO_ACCOUNT_DUPLICATE.toException();
            }
            account.setAccountNoHash(accountHash);
            account.setAccountNoMasked(maskAccountNo(accountNo));
        }
        return BrokerAccountVO.from(accountRepository.save(account));
    }

    /**
     * 校验同一投资组合下「券商机构 + 账户类型」唯一（自定义机构按机构名称 + 账户类型判重）。
     */
    private void validatePortfolioAccountUnique(Long userId, UserBrokerAccount target) {
        String targetCode = normalizeBrokerCodeForUniqueness(target.getBrokerCode());
        boolean isCustomBroker = "OTHER".equals(targetCode) || "BROKER".equals(targetCode);
        List<UserBrokerAccount> existingAccounts = accountRepository
                .findAllByPortfolioIdAndUserIdAndDeletedFalseOrderByCreateTimeAsc(target.getPortfolioId(), userId);
        for (UserBrokerAccount existing : existingAccounts) {
            if (target.getId() != null && target.getId().equals(existing.getId())) {
                continue;
            }
            if (!target.getAccountType().equalsIgnoreCase(existing.getAccountType())) {
                continue;
            }
            String existingCode = normalizeBrokerCodeForUniqueness(existing.getBrokerCode());
            boolean sameBroker = isCustomBroker
                    ? (("OTHER".equals(existingCode) || "BROKER".equals(existingCode))
                            && StringUtils.equalsIgnoreCase(target.getBrokerName(), existing.getBrokerName()))
                    : targetCode.equals(existingCode);
            if (sameBroker) {
                throw new BusinessException(
                        ExceptionEnum.PORTFOLIO_ACCOUNT_DUPLICATE,
                        "当前组合下已存在相同券商与账户类型的账户"
                );
            }
        }
    }

    private String normalizeBrokerCodeForUniqueness(String brokerCode) {
        String upper = StringUtils.defaultString(brokerCode).trim().toUpperCase(Locale.ROOT);
        return "EASTMONEY".equals(upper) ? "EM" : upper;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteAccount(Long accountId) {
        UserBrokerAccount account = getAccount(accountId, UserContext.requireCurrentUserId());
        accountSnapshotRepository.deleteByAccountId(account.getId());
        positionRepository.deleteByAccountId(account.getId());
        cashRepository.deleteByAccountId(account.getId());
        tradeRepository.deleteByAccountId(account.getId());
        importBatchRepository.deleteByAccountId(account.getId());
        accountRepository.delete(account);
    }

    @Transactional(rollbackFor = Exception.class)
    public PortfolioImportResultVO saveTrades(PortfolioTradeBatchReqVO reqVO) {
        Long userId = UserContext.requireCurrentUserId();
        UserBrokerAccount account = getAccount(reqVO.getAccountId(), userId);
        String source = StringUtils.defaultIfBlank(reqVO.getSource(), "MANUAL").toUpperCase();

        UserPortfolioImportBatch batch = new UserPortfolioImportBatch();
        batch.setAccountId(account.getId());
        batch.setSource(source);
        batch.setSourceFileName(StringUtils.trimToNull(reqVO.getSourceFileName()));
        batch.setSourceFileHash(StringUtils.trimToNull(reqVO.getSourceFileHash()));
        batch.setStatus("PROCESSING");
        batch.setTotalCount(reqVO.getTrades().size());
        batch = importBatchRepository.save(batch);

        int successCount = 0;
        int skipCount = 0;
        for (PortfolioTradeSaveReqVO item : reqVO.getTrades()) {
            validateTrade(item);
            UserPortfolioTrade trade = toTrade(account.getId(), batch.getId(), source, item);
            if (tradeRepository.existsByAccountIdAndDedupKey(account.getId(), trade.getDedupKey())) {
                skipCount++;
            } else {
                tradeRepository.save(trade);
                successCount++;
            }
        }
        // 券商同步渠道（EM_WEB/EASYTRADER）的持仓与资产由接口快照直取落库
        // （replacePositionsFromBroker，由 PortfolioBrokerSyncService 同步时调用）；
        // 其成交接口只提供增量数据，用它重算会因历史持仓缺失把持仓错误清零，故不在此重算
        if (!isBrokerSyncChannel(source)) {
            rebuildPositions(account, isLenientOverSellSource(account, source));
        }
        batch.setSuccessCount(successCount);
        batch.setSkipCount(skipCount);
        batch.setStatus("SUCCESS");
        batch.setFinishTime(LocalDateTime.now());
        importBatchRepository.save(batch);
        return new PortfolioImportResultVO(batch.getId(), batch.getTotalCount(), successCount, skipCount);
    }

    @Transactional(rollbackFor = Exception.class)
    public PortfolioImportResultVO initializePosition(PortfolioPositionInitReqVO reqVO) {
        PortfolioTradeSaveReqVO trade = new PortfolioTradeSaveReqVO();
        trade.setAssetType(reqVO.getAssetType());
        trade.setMarket(reqVO.getMarket());
        trade.setAssetCode(reqVO.getAssetCode());
        trade.setAssetName(reqVO.getAssetName());
        trade.setTradeType("POSITION_INIT");
        trade.setTradeTime(reqVO.getPositionTime() == null ? LocalDateTime.now() : reqVO.getPositionTime());
        trade.setQuantity(reqVO.getQuantity());
        trade.setPrice(reqVO.getCostPrice());
        trade.setGrossAmount(reqVO.getQuantity().multiply(reqVO.getCostPrice()));
        trade.setCurrency(reqVO.getCurrency());
        trade.setRemark(reqVO.getRemark());

        PortfolioTradeBatchReqVO batch = new PortfolioTradeBatchReqVO();
        batch.setAccountId(reqVO.getAccountId());
        batch.setSource("MANUAL");
        batch.setTrades(List.of(trade));
        return saveTrades(batch);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reverseTrade(Long accountId, Long tradeId) {
        Long userId = UserContext.requireCurrentUserId();
        UserBrokerAccount account = getAccount(accountId, userId);
        UserPortfolioTrade trade = tradeRepository.findByIdAndAccountId(tradeId, accountId)
                .orElseThrow(ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL::toException);
        reverseTrade(account, trade);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reverseTrade(Long tradeId) {
        UserPortfolioTrade trade = tradeRepository.findById(tradeId)
                .orElseThrow(ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL::toException);
        UserBrokerAccount account = getAccount(trade.getAccountId(), UserContext.requireCurrentUserId());
        reverseTrade(account, trade);
    }

    private void reverseTrade(UserBrokerAccount account, UserPortfolioTrade trade) {
        if (!"REVERSED".equals(trade.getStatus())) {
            trade.setStatus("REVERSED");
            tradeRepository.save(trade);
            rebuildPositions(account);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void reverseImportBatch(Long accountId, Long batchId) {
        Long userId = UserContext.requireCurrentUserId();
        UserBrokerAccount account = getAccount(accountId, userId);
        UserPortfolioImportBatch batch = importBatchRepository.findByIdAndAccountId(batchId, accountId)
                .orElseThrow(ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL::toException);
        reverseImportBatch(account, batch);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reverseImportBatch(Long batchId) {
        UserPortfolioImportBatch batch = importBatchRepository.findById(batchId)
                .orElseThrow(ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL::toException);
        UserBrokerAccount account = getAccount(batch.getAccountId(), UserContext.requireCurrentUserId());
        reverseImportBatch(account, batch);
    }

    private void reverseImportBatch(UserBrokerAccount account, UserPortfolioImportBatch batch) {
        if (!"REVERSED".equals(batch.getStatus())) {
            List<UserPortfolioTrade> trades = tradeRepository.findAllByImportBatchIdAndAccountId(batch.getId(), account.getId());
            for (UserPortfolioTrade trade : trades) {
                trade.setStatus("REVERSED");
            }
            tradeRepository.saveAll(trades);
            batch.setStatus("REVERSED");
            batch.setFinishTime(LocalDateTime.now());
            importBatchRepository.save(batch);
            rebuildPositions(account);
        }
    }

    public Page<PortfolioTradeVO> getTrades(Long accountId, Pageable pageable) {
        UserBrokerAccount account = getAccount(accountId, UserContext.requireCurrentUserId());
        return tradeRepository.findAllByAccountIdOrderByTradeTimeDescIdDesc(accountId, pageable)
                .map(trade -> PortfolioTradeVO.from(trade, account.getAccountName()));
    }

    public Page<PortfolioTradeVO> getTrades(Long portfolioId, Long accountId, Pageable pageable) {
        Long userId = UserContext.requireCurrentUserId();
        getPortfolio(portfolioId, userId);
        List<UserBrokerAccount> accounts = getTargetAccounts(portfolioId, accountId, userId);
        if (accounts.isEmpty()) {
            return Page.empty(pageable);
        }
        Map<Long, String> accountNames = accounts.stream().collect(Collectors.toMap(
                UserBrokerAccount::getId, UserBrokerAccount::getAccountName));
        return tradeRepository.findAllByAccountIdInOrderByTradeTimeDescIdDesc(accountNames.keySet(), pageable)
                .map(trade -> PortfolioTradeVO.from(trade, accountNames.get(trade.getAccountId())));
    }

    public List<PortfolioTradeVO> getTradesByAssetCode(String assetCode) {
        if (StringUtils.isBlank(assetCode)) {
            return List.of();
        }
        Long userId = UserContext.requireCurrentUserId();
        List<UserBrokerAccount> accounts = accountRepository.findAllByUserIdAndDeletedFalse(userId);
        if (accounts.isEmpty()) {
            return List.of();
        }
        Map<Long, String> accountNames = accounts.stream().collect(Collectors.toMap(
                UserBrokerAccount::getId, UserBrokerAccount::getAccountName));

        String rawCode = assetCode.trim();
        String normalizedCode = normalizeAssetCode("STOCK", null, rawCode);
        String plain = plainCode(rawCode);
        Set<String> searchCodes = new HashSet<>();
        if (normalizedCode != null) {
            searchCodes.add(normalizedCode.toLowerCase());
            searchCodes.add(normalizedCode.toUpperCase());
        }
        if (plain != null) {
            searchCodes.add(plain.toLowerCase());
            searchCodes.add(plain.toUpperCase());
        }
        searchCodes.add(rawCode.toLowerCase());
        searchCodes.add(rawCode.toUpperCase());

        return tradeRepository.findAllByAccountIdInAndAssetCodeInAndStatusOrderByTradeTimeAscIdAsc(
                        accountNames.keySet(), searchCodes, "NORMAL")
                .stream()
                .map(trade -> PortfolioTradeVO.from(trade, accountNames.get(trade.getAccountId())))
                .toList();
    }

    public List<PortfolioImportBatchVO> getImportBatches(Long accountId) {
        getAccount(accountId, UserContext.requireCurrentUserId());
        return importBatchRepository.findAllByAccountIdOrderByCreateTimeDesc(accountId)
                .stream().map(PortfolioImportBatchVO::from).toList();
    }

    public List<PortfolioImportBatchVO> getImportBatches(Long portfolioId, Long accountId) {
        Long userId = UserContext.requireCurrentUserId();
        getPortfolio(portfolioId, userId);
        List<Long> accountIds = getTargetAccounts(portfolioId, accountId, userId).stream()
                .map(UserBrokerAccount::getId)
                .toList();
        if (accountIds.isEmpty()) {
            return List.of();
        }
        return importBatchRepository.findAllByAccountIdInOrderByCreateTimeDesc(accountIds)
                .stream().map(PortfolioImportBatchVO::from).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveCash(PortfolioCashSaveReqVO reqVO) {
        getAccount(reqVO.getAccountId(), UserContext.requireCurrentUserId());
        if ((reqVO.getAvailableBalance() != null && reqVO.getAvailableBalance().compareTo(reqVO.getTotalBalance()) > 0)
                || (reqVO.getWithdrawableBalance() != null && reqVO.getWithdrawableBalance().compareTo(reqVO.getTotalBalance()) > 0)
                || (reqVO.getFrozenBalance() != null && reqVO.getFrozenBalance().compareTo(reqVO.getTotalBalance()) > 0)) {
            throw ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL.toException();
        }
        String currency = reqVO.getCurrency().toUpperCase();
        UserPortfolioCash cash = cashRepository.findByAccountIdAndCurrency(reqVO.getAccountId(), currency)
                .orElseGet(UserPortfolioCash::new);
        cash.setAccountId(reqVO.getAccountId());
        cash.setCurrency(currency);
        cash.setTotalBalance(reqVO.getTotalBalance());
        cash.setAvailableBalance(reqVO.getAvailableBalance());
        cash.setWithdrawableBalance(reqVO.getWithdrawableBalance());
        cash.setFrozenBalance(reqVO.getFrozenBalance());
        cashRepository.save(cash);
        UserBrokerAccount account = accountRepository.findById(reqVO.getAccountId()).orElse(null);
        if (account != null) {
            rebuildAccountHistoricalSnapshots(account);
        }
    }

    public List<UserPortfolioCash> getCash(Long accountId) {
        getAccount(accountId, UserContext.requireCurrentUserId());
        return cashRepository.findAllByAccountIdOrderByCurrencyAsc(accountId);
    }

    public List<UserPortfolioCash> getCash(Long portfolioId, Long accountId) {
        Long userId = UserContext.requireCurrentUserId();
        getPortfolio(portfolioId, userId);
        List<Long> accountIds = getTargetAccounts(portfolioId, accountId, userId).stream()
                .map(UserBrokerAccount::getId)
                .toList();
        if (accountIds.isEmpty()) {
            return List.of();
        }
        return cashRepository.findAllByAccountIdIn(accountIds);
    }

    @Transactional(rollbackFor = Exception.class)
    public List<PortfolioPositionVO> getPositions(Long portfolioId, Long accountId) {
        Long userId = UserContext.requireCurrentUserId();
        UserPortfolio portfolio = getPortfolio(portfolioId, userId);
        List<UserBrokerAccount> accounts = getTargetAccounts(portfolioId, accountId, userId);
        refreshPositionPrices(accounts);
        return buildPositionVOs(portfolio, accounts);
    }

    @Transactional(rollbackFor = Exception.class)
    public PortfolioOverviewVO getOverview(Long portfolioId) {
        Long userId = UserContext.requireCurrentUserId();
        UserPortfolio portfolio = getPortfolio(portfolioId, userId);
        List<UserBrokerAccount> accounts = getTargetAccounts(portfolioId, null, userId);
        return buildOverview(portfolio, accounts);
    }

    private PortfolioOverviewVO buildOverview(UserPortfolio portfolio, List<UserBrokerAccount> accounts) {
        refreshPositionPrices(accounts);
        List<PortfolioPositionVO> positions = buildPositionVOs(portfolio, accounts);
        List<Long> accountIds = accounts.stream().map(UserBrokerAccount::getId).toList();
        List<UserPortfolioCash> cashList = accountIds.isEmpty() ? List.of() : cashRepository.findAllByAccountIdIn(accountIds);

        List<UserPortfolioCash> baseCurrencyCashList = cashList.stream()
                .filter(cash -> portfolio.getBaseCurrency().equals(cash.getCurrency()))
                .toList();
        BigDecimal cashAmount = BigDecimal.ZERO;
        BigDecimal availableCash = BigDecimal.ZERO;
        BigDecimal withdrawableCash = BigDecimal.ZERO;
        BigDecimal frozenCash = BigDecimal.ZERO;
        for (UserPortfolioCash cash : baseCurrencyCashList) {
            BigDecimal total = cash.getTotalBalance() != null ? cash.getTotalBalance() : BigDecimal.ZERO;
            BigDecimal available = cash.getAvailableBalance() != null ? cash.getAvailableBalance() : total;
            BigDecimal withdrawable = cash.getWithdrawableBalance() != null ? cash.getWithdrawableBalance() : available;
            BigDecimal frozen = cash.getFrozenBalance() != null ? cash.getFrozenBalance() : BigDecimal.ZERO;
            cashAmount = cashAmount.add(total);
            availableCash = availableCash.add(available);
            withdrawableCash = withdrawableCash.add(withdrawable);
            frozenCash = frozenCash.add(frozen);
        }
        BigDecimal marketValue = positions.stream().filter(item -> portfolio.getBaseCurrency().equals(item.getCurrency()))
                .map(PortfolioPositionVO::getMarketValue).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal costAmount = positions.stream().filter(item -> portfolio.getBaseCurrency().equals(item.getCurrency()))
                .map(PortfolioPositionVO::getCostAmount).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal unrealizedProfit = positions.stream().filter(item -> portfolio.getBaseCurrency().equals(item.getCurrency()))
                .map(PortfolioPositionVO::getUnrealizedProfit).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<BigDecimal> dayIncomes = positions.stream()
                .filter(item -> portfolio.getBaseCurrency().equals(item.getCurrency()))
                .map(PortfolioPositionVO::getDayIncome)
                .filter(Objects::nonNull)
                .toList();
        BigDecimal dayIncome = dayIncomes.isEmpty() ? null
                : dayIncomes.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal prevMarketValue = dayIncome == null ? null : marketValue.subtract(dayIncome);
        BigDecimal dayIncomeRate = (dayIncome == null || prevMarketValue == null || prevMarketValue.signum() <= 0)
                ? null
                : dayIncome.multiply(BigDecimal.valueOf(100)).divide(prevMarketValue, 4, RoundingMode.HALF_UP);

        PortfolioOverviewVO result = new PortfolioOverviewVO();
        result.setPortfolioId(portfolio.getId());
        result.setPortfolioName(portfolio.getName());
        result.setBaseCurrency(portfolio.getBaseCurrency());
        result.setCashAmount(cashAmount);
        result.setAvailableCash(availableCash);
        result.setWithdrawableCash(withdrawableCash);
        result.setFrozenCash(frozenCash);
        result.setMarketValue(marketValue);
        result.setTotalAsset(cashAmount.add(marketValue));
        result.setCostAmount(costAmount);
        result.setUnrealizedProfit(unrealizedProfit);
        result.setUnrealizedProfitRate(costAmount.signum() == 0 ? null
                : unrealizedProfit.multiply(BigDecimal.valueOf(100)).divide(costAmount, 4, RoundingMode.HALF_UP));
        result.setDayIncome(dayIncome);
        result.setDayIncomeRate(dayIncomeRate);
        result.setPositionCount(positions.size());
        result.setUnpricedAssetCount((int) positions.stream().filter(item -> item.getLatestPrice() == null).count());
        result.setUnsupportedCurrencyCount((int) (cashList.stream()
                .filter(cash -> !portfolio.getBaseCurrency().equals(cash.getCurrency())).count()
                + positions.stream().filter(position -> !portfolio.getBaseCurrency().equals(position.getCurrency())).count()));
        result.setCalculateTime(LocalDateTime.now());
        result.setPositions(positions);
        return result;
    }

    /**
     * 固化 AI 会诊使用的完整业务快照。
     * <p>
     * 持仓、成本和盈亏沿用 Java 服务现有计算口径；历史数据只读取限定时间和数量范围，
     * 并通过专用 VO 排除账户号码、外部流水号及交易备注等非必要信息。
     */
    @Transactional(rollbackFor = Exception.class)
    public PortfolioDiagnosisContextVO getDiagnosisContext(Long portfolioId) {
        // 先按当前登录用户查询组合和账户，确保无法读取其他用户的持仓数据。
        Long userId = UserContext.requireCurrentUserId();
        UserPortfolio portfolio = getPortfolio(portfolioId, userId);
        List<UserBrokerAccount> accounts = getTargetAccounts(portfolioId, null, userId);

        // 复用资产概览的行情刷新和计算口径，AI 服务只消费结果，不重复计算持仓。
        PortfolioOverviewVO overview = buildOverview(portfolio, accounts);
        List<PortfolioPositionVO> positions = overview.getPositions();
        List<Long> accountIds = accounts.stream().map(UserBrokerAccount::getId).toList();
        Map<Long, String> accountNames = accounts.stream()
                .collect(Collectors.toMap(UserBrokerAccount::getId, UserBrokerAccount::getAccountName));

        // 历史快照和交易使用统一回看起点，交易数量另设上限，避免 AI 上下文无限增长。
        LocalDate today = LocalDate.now();
        LocalDate historyStart = today.minusDays(PortfolioDiagnosisConstant.DIAGNOSIS_HISTORY_DAYS);

        // 没有券商账户时直接使用空集合，避免生成无意义的 in 查询。
        List<UserPortfolioCash> cashList = accountIds.isEmpty() ? List.of() : cashRepository.findAllByAccountIdIn(accountIds);
        List<UserPortfolioAccountSnapshot> snapshots = accountIds.isEmpty() ?
                List.of() :
                accountSnapshotRepository.findAllByAccountIdInAndSnapshotDateBetweenOrderBySnapshotDateAsc(
                        accountIds, historyStart, today);
        List<UserPortfolioTrade> trades = accountIds.isEmpty() ?
                List.of() :
                tradeRepository.findAllByAccountIdInAndStatusAndTradeTimeGreaterThanEqualOrderByTradeTimeDescIdDesc(
                        accountIds, "NORMAL", historyStart.atStartOfDay(),
                        PageRequest.of(0, PortfolioDiagnosisConstant.DIAGNOSIS_TRADE_LIMIT));

        // 组装稳定的版本化契约；专用账户和交易 VO 会主动裁剪非会诊必需的敏感字段。
        PortfolioDiagnosisContextVO result = new PortfolioDiagnosisContextVO();
        result.setSchemaVersion("1.0");
        result.setGeneratedAt(LocalDateTime.now());
        result.setTradeRangeStart(historyStart);
        result.setTradeLimit(PortfolioDiagnosisConstant.DIAGNOSIS_TRADE_LIMIT);
        result.setPortfolio(PortfolioDiagnosisPortfolioVO.from(portfolio));
        result.setOverview(overview);
        result.setAccounts(accounts.stream().map(PortfolioDiagnosisAccountVO::from).toList());

        List<PortfolioDiagnosisCashVO> cashBalances = cashList.stream().map(cash -> {
            PortfolioDiagnosisCashVO item = new PortfolioDiagnosisCashVO();
            item.setAccountId(cash.getAccountId());
            item.setAccountName(accountNames.get(cash.getAccountId()));
            item.setCurrency(cash.getCurrency());
            item.setTotalBalance(cash.getTotalBalance());
            item.setAvailableBalance(cash.getAvailableBalance());
            item.setFrozenBalance(cash.getFrozenBalance());
            item.setUpdateTime(cash.getUpdateTime());
            return item;
        }).toList();
        result.setCashBalances(cashBalances);

        result.setPositions(positions);

        List<PortfolioDiagnosisSnapshotVO> assetSnapshots = snapshots.stream().map(snapshot -> {
            PortfolioDiagnosisSnapshotVO item = new PortfolioDiagnosisSnapshotVO();
            item.setAccountId(snapshot.getAccountId());
            item.setAccountName(accountNames.get(snapshot.getAccountId()));
            item.setSnapshotDate(snapshot.getSnapshotDate());
            item.setCurrency(snapshot.getCurrency());
            item.setCashAmount(snapshot.getCashAmount());
            item.setMarketValue(snapshot.getMarketValue());
            item.setTotalAsset(snapshot.getTotalAsset());
            item.setCostAmount(snapshot.getCostAmount());
            item.setUnrealizedProfit(snapshot.getUnrealizedProfit());
            item.setUnpricedAssetCount(snapshot.getUnpricedAssetCount());
            return item;
        }).toList();
        result.setAssetSnapshots(assetSnapshots);

        List<PortfolioDiagnosisTradeVO> recentTrades = trades.stream()
                .map(trade -> PortfolioDiagnosisTradeVO.from(trade, accountNames.get(trade.getAccountId())))
                .toList();
        result.setRecentTrades(recentTrades);

        // 质量信息显式标记缺价、行情滞后和未进行汇率折算的数据，供后续角色限制结论范围。
        result.setDataQuality(PortfolioDiagnosisQualityVO.from(portfolio, positions, cashList));

        // 数据截止日期取所有业务数据中的最新日期；完全没有业务数据时保持为空，而非使用当前日期冒充。
        Stream<LocalDate> quoteDates = positions.stream().map(PortfolioPositionVO::getQuoteDate);
        Stream<LocalDate> snapshotDates = snapshots.stream().map(UserPortfolioAccountSnapshot::getSnapshotDate);
        Stream<LocalDate> tradeDates = trades.stream().map(UserPortfolioTrade::getTradeTime)
                .filter(Objects::nonNull).map(LocalDateTime::toLocalDate);
        Stream<LocalDate> cashDates = cashList.stream().map(UserPortfolioCash::getUpdateTime)
                .filter(Objects::nonNull).map(LocalDateTime::toLocalDate);

        LocalDate dataAsOf = Stream.of(quoteDates, snapshotDates, tradeDates, cashDates)
                .flatMap(Function.identity()).filter(Objects::nonNull).max(LocalDate::compareTo).orElse(null);
        result.setDataAsOf(dataAsOf);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public void generateSnapshot(Long portfolioId, LocalDate snapshotDate) {
        Long userId = UserContext.requireCurrentUserId();
        getPortfolio(portfolioId, userId);
        List<UserBrokerAccount> accounts = getTargetAccounts(portfolioId, null, userId);
        for (UserBrokerAccount account : accounts) {
            rebuildAccountHistoricalSnapshots(account);
        }
    }

    public List<UserPortfolioAccountSnapshot> getSnapshots(Long portfolioId, LocalDate startDate, LocalDate endDate) {
        Long userId = UserContext.requireCurrentUserId();
        getPortfolio(portfolioId, userId);
        List<Long> accountIds = getTargetAccounts(portfolioId, null, userId).stream()
                .map(UserBrokerAccount::getId).toList();
        if (accountIds.isEmpty()) {
            return List.of();
        }
        LocalDate end = endDate == null ? LocalDate.now() : endDate;
        LocalDate start = startDate == null ? end.minusYears(1) : startDate;
        if (start.isAfter(end)) {
            throw ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL.toException();
        }
        return accountSnapshotRepository.findAllByAccountIdInAndSnapshotDateBetweenOrderBySnapshotDateAsc(
                accountIds, start, end);
    }

    private void rebuildPositions(UserBrokerAccount account) {
        rebuildPositions(account, false);
    }

    /**
     * 卖出超持仓是否按宽松模式处理（钳制清仓而非报错）。
     * 东财自动同步（EM_WEB）与客户端同步（EASYTRADER）只有当日成交、无历史持仓流水，
     * 卖出必然"超额"；东财交割单文件导入同理。招商（CMS）及手动录入保持严格校验。
     */
    private boolean isLenientOverSellSource(UserBrokerAccount account, String source) {
        String normalizedSource = StringUtils.defaultString(source).toUpperCase(Locale.ROOT);
        if ("EASYTRADER".equals(normalizedSource) || "EM_WEB".equals(normalizedSource)) {
            return true;
        }
        String syncMode = StringUtils.defaultString(account.getSyncMode()).toUpperCase(Locale.ROOT);
        String brokerCode = StringUtils.defaultString(account.getBrokerCode()).toUpperCase(Locale.ROOT);
        return "EM_WEB".equals(syncMode) || "EM".equals(brokerCode) || "EASTMONEY".equals(brokerCode);
    }

    /** 是否为券商自动同步渠道（持仓以接口快照为准，不用成交流水重算） */
    private boolean isBrokerSyncChannel(String source) {
        String normalized = StringUtils.defaultString(source).toUpperCase(Locale.ROOT);
        return "EASYTRADER".equals(normalized) || "EM_WEB".equals(normalized);
    }

    /** 券商持仓快照在 stock_sync 表中的键前缀（按账户隔离） */
    private static final String BROKER_SNAPSHOT_KEY_PREFIX = "portfolio_broker_snapshot_";

    /** 持久化最近一次成功同步的券商持仓快照（Cookie 失效后页面仍可展示该数据） */
    public void saveBrokerSnapshot(Long accountId, BrokerPositionSnapshotVO snapshot) {
        try {
            StockSync stored = stockSyncRepository.findByName(BROKER_SNAPSHOT_KEY_PREFIX + accountId);
            if (stored == null) {
                stored = new StockSync();
                stored.setName(BROKER_SNAPSHOT_KEY_PREFIX + accountId);
            }
            stored.setValue(objectMapper.writeValueAsString(snapshot));
            stockSyncRepository.save(stored);
        } catch (RuntimeException | IOException exception) {
            // 持久化失败不影响本次同步结果，仅下次打开页面看不到缓存
            log.warn("券商持仓快照持久化失败: accountId={}", accountId, exception);
        }
    }

    /** 读取最近一次成功同步的券商持仓快照（无则返回 null，前端展示引导文案） */
    public BrokerPositionSnapshotVO getBrokerSnapshot(Long accountId) {
        try {
            StockSync stored = stockSyncRepository.findByName(BROKER_SNAPSHOT_KEY_PREFIX + accountId);
            if (stored == null || StringUtils.isBlank(stored.getValue())) {
                return null;
            }
            return objectMapper.readValue(stored.getValue(), BrokerPositionSnapshotVO.class);
        } catch (RuntimeException | IOException exception) {
            log.warn("券商持仓快照读取失败: accountId={}", accountId, exception);
            return null;
        }
    }

    /**
     * 用券商接口持仓快照覆盖本地持仓（全部为券商口径原值，本地不做推算）。
     *
     * <p>券商渠道的成交接口只提供增量数据（当日至最近若干日），账户历史持仓不在其中，
     * 用成交流水重算必然把持仓错误清零，因此这类账户的持仓以此方法为准：
     * 持仓数量/可用数量/成本价/最新价/市值/持仓盈亏均直取接口值，
     * 资金可用/冻结同步写入现金表（总资产含证券市值，不写现金余额以免重复计账）。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void replacePositionsFromBroker(Long accountId, Long userId, BrokerPositionSnapshotVO snapshot) {
        UserBrokerAccount account = getAccount(accountId, userId);
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();

        // 旧持仓按代码留存：jywg 盘前/非交易时段返回的最新价/市值/盈亏为空，
        // 这些字段用旧值兜底，避免把上一次同步的有效数据清成 NULL
        Map<String, UserPortfolioPosition> previousByCode = positionRepository
                .findAllByAccountIdOrderByMarketValueDesc(account.getId()).stream()
                .collect(Collectors.toMap(UserPortfolioPosition::getAssetCode, item -> item, (first, second) -> first));

        List<UserPortfolioPosition> positions = new ArrayList<>();
        for (BrokerPositionItemVO item : snapshot.getPositions()) {
            if (StringUtils.isBlank(item.getSecurityCode()) || item.getHoldingQuantity() == null
                    || item.getHoldingQuantity().signum() <= 0) {
                continue;
            }
            UserPortfolioPosition previous = previousByCode.get(item.getSecurityCode());
            UserPortfolioPosition position = new UserPortfolioPosition();
            position.setAccountId(account.getId());
            position.setAssetType(brokerAssetType(item.getSecurityCode()));
            position.setMarket(StockUtils.market(item.getSecurityCode()));
            position.setAssetCode(item.getSecurityCode());
            position.setAssetName(item.getSecurityName());
            position.setCurrency("CNY");
            position.setQuantity(item.getHoldingQuantity());
            position.setAvailableQuantity(item.getEnableQuantity() == null
                    ? item.getHoldingQuantity() : item.getEnableQuantity());
            position.setCostPrice(item.getCostPrice());
            position.setKeepCostPrice(item.getKeepCostPrice() != null ? item.getKeepCostPrice()
                    : previous != null ? previous.getKeepCostPrice() : null);
            // 成本额按券商成本价×数量推算；摊薄成本价可为负，属券商正常口径，原样保留
            position.setCostAmount(item.getCostPrice() == null
                    ? null : item.getCostPrice().multiply(item.getHoldingQuantity()));
            // 最新价/市值/盈亏盘前或非交易时段可能为空：空值保留上一次同步的旧值（最后已知价模式）
            position.setLatestPrice(item.getLastPrice() != null ? item.getLastPrice()
                    : previous != null ? previous.getLatestPrice() : null);
            position.setMarketValue(item.getMarketValue() != null ? item.getMarketValue()
                    : previous != null ? previous.getMarketValue() : null);
            position.setUnrealizedProfit(item.getIncome() != null ? item.getIncome()
                    : previous != null ? previous.getUnrealizedProfit() : null);
            position.setIncomeRate(item.getIncomeRate() != null ? item.getIncomeRate()
                    : previous != null ? previous.getIncomeRate() : null);
            position.setDayIncome(item.getDayIncome() != null ? item.getDayIncome()
                    : previous != null ? previous.getDayIncome() : null);
            position.setDayIncomeRate(item.getDayIncomeRate() != null ? item.getDayIncomeRate()
                    : previous != null ? previous.getDayIncomeRate() : null);
            position.setQuoteDate(today);
            position.setCalculateTime(now);
            positions.add(position);
        }
        positionRepository.deleteByAccountId(account.getId());
        positionRepository.saveAll(positions);

        if (snapshot.getEnableBalance() != null
                || snapshot.getFetchBalance() != null
                || snapshot.getFrozenBalance() != null) {
            BigDecimal available = snapshot.getEnableBalance() == null
                    ? BigDecimal.ZERO : snapshot.getEnableBalance();
            BigDecimal frozen = snapshot.getFrozenBalance() == null
                    ? BigDecimal.ZERO : snapshot.getFrozenBalance();
            UserPortfolioCash cash = cashRepository.findByAccountIdAndCurrency(account.getId(), "CNY")
                    .orElseGet(UserPortfolioCash::new);
            cash.setAccountId(account.getId());
            cash.setCurrency("CNY");
            cash.setAvailableBalance(available);
            cash.setWithdrawableBalance(snapshot.getFetchBalance());
            cash.setFrozenBalance(frozen);
            cash.setTotalBalance(available.add(frozen));
            cashRepository.save(cash);
        }
        rebuildAccountHistoricalSnapshots(account);
    }

    /** 券商持仓代码推断资产类型（ETF 前缀 → ETF，债券代码 → BOND，其余 STOCK） */
    private String brokerAssetType(String assetCode) {
        if (StockUtils.isBond(assetCode)) {
            return "BOND";
        }
        if (assetCode.length() >= 2 && BROKER_ETF_PREFIXES.contains(assetCode.substring(0, 2))) {
            return "ETF";
        }
        return "STOCK";
    }

    /**
     * 全量重算账户持仓。
     *
     * @param lenientOverSell 卖出超持仓时的处理：false 严格模式抛异常（手动录入/招商文件，
     *                        数据可追溯、必须准确）；true 宽松模式按现有数量钳制扣减并告警
     *                        （东财等自动同步/交割单导入只有当日成交，账户此前历史持仓不在
     *                        流水里，卖出必然"超额"，属正常业务形态而非数据错误）
     */
    private void rebuildPositions(UserBrokerAccount account, boolean lenientOverSell) {
        Map<String, UserPortfolioPosition> positionMap = new LinkedHashMap<>();
        for (UserPortfolioTrade trade : tradeRepository
                .findAllByAccountIdAndStatusOrderByTradeTimeAscIdAsc(account.getId(), "NORMAL")) {
            if (!POSITION_IN_TYPES.contains(trade.getTradeType()) && !POSITION_OUT_TYPES.contains(trade.getTradeType())) {
                continue;
            }
            String key = trade.getAssetType() + ":" + trade.getAssetCode();
            UserPortfolioPosition position = positionMap.computeIfAbsent(key, ignored -> {
                UserPortfolioPosition value = new UserPortfolioPosition();
                value.setAccountId(account.getId());
                value.setAssetType(trade.getAssetType());
                value.setMarket(trade.getMarket());
                value.setAssetCode(trade.getAssetCode());
                value.setAssetName(trade.getAssetName());
                value.setCurrency(trade.getCurrency());
                value.setQuantity(BigDecimal.ZERO);
                value.setCostAmount(BigDecimal.ZERO);
                return value;
            });
            BigDecimal quantity = trade.getQuantity();
            if (POSITION_IN_TYPES.contains(trade.getTradeType())) {
                position.setQuantity(position.getQuantity().add(quantity));
                if (!"DIVIDEND_SHARE".equals(trade.getTradeType())) {
                    position.setCostAmount(position.getCostAmount().add(calculateIncomingCost(trade)));
                }
            } else {
                if (position.getQuantity().compareTo(quantity) < 0) {
                    if (!lenientOverSell) {
                        throw new BusinessException(ExceptionEnum.PORTFOLIO_POSITION_INSUFFICIENT,
                                trade.getAssetCode() + "卖出或转出数量超过当前持仓");
                    }
                    // 宽松模式：历史持仓不在本流水内，按现有数量钳制扣减（数量归 0、成本全扣）
                    log.warn("账户 {} 流水 {} 卖出数量 {} 超过当前持仓 {}，已按清仓处理（历史持仓不在导入流水内）",
                            account.getId(), trade.getId(), quantity, position.getQuantity());
                    quantity = position.getQuantity();
                }
                BigDecimal reducedCost = position.getQuantity().signum() == 0 ? BigDecimal.ZERO
                        : position.getCostAmount().multiply(quantity)
                        .divide(position.getQuantity(), 8, RoundingMode.HALF_UP);
                position.setQuantity(position.getQuantity().subtract(quantity));
                position.setCostAmount(position.getCostAmount().subtract(reducedCost));
            }
            position.setAssetName(StringUtils.defaultIfBlank(trade.getAssetName(), position.getAssetName()));
        }

        positionRepository.deleteByAccountId(account.getId());
        LocalDateTime now = LocalDateTime.now();
        List<UserPortfolioPosition> positions = positionMap.values().stream()
                .filter(position -> position.getQuantity().signum() > 0)
                .peek(position -> {
                    position.setAvailableQuantity(position.getQuantity());
                    position.setCostPrice(position.getCostAmount().divide(position.getQuantity(), 8, RoundingMode.HALF_UP));
                    position.setCalculateTime(now);
                }).toList();
        positionRepository.saveAll(positions);
        refreshPositionPrices(List.of(account));
        rebuildAccountHistoricalSnapshots(account);
    }

    private void refreshPositionPrices(List<UserBrokerAccount> accounts) {
        if (accounts.isEmpty()) {
            return;
        }
        List<Long> accountIds = accounts.stream().map(UserBrokerAccount::getId).toList();
        List<UserPortfolioPosition> positions = positionRepository.findAllByAccountIdInOrderByMarketValueDesc(accountIds);
        List<String> quoteCodes = positions.stream()
                .filter(position -> "STOCK".equals(position.getAssetType()) || "ETF".equals(position.getAssetType()))
                .map(UserPortfolioPosition::getAssetCode).distinct().toList();
        Map<String, StockQuote> quoteMap = quoteCodes.isEmpty() ? Map.of() : stockQuoteRepository.findByCodeIn(quoteCodes).stream()
                .collect(Collectors.toMap(StockQuote::getCode, quote -> quote, (first, second) -> first));

        for (UserPortfolioPosition position : positions) {
            BigDecimal latestPrice = null;
            LocalDate quoteDate = null;
            if ("STOCK".equals(position.getAssetType()) || "ETF".equals(position.getAssetType())) {
                StockQuote quote = quoteMap.get(position.getAssetCode());
                if (quote != null) {
                    latestPrice = quote.getLatestPrice();
                    quoteDate = quote.getCreatedAt() == null ? null : quote.getCreatedAt().toLocalDate();
                    position.setAssetName(StringUtils.defaultIfBlank(position.getAssetName(), quote.getName()));
                }
            } else if ("FUND".equals(position.getAssetType())) {
                List<StockFundNetValue> netValues = fundNetValueRepository.findLatestByFundCode(
                        plainCode(position.getAssetCode()), org.springframework.data.domain.PageRequest.of(0, 1));
                if (!netValues.isEmpty()) {
                    latestPrice = netValues.get(0).getUnitNav();
                    quoteDate = netValues.get(0).getNavDate() == null ? null : netValues.get(0).getNavDate().toLocalDate();
                }
            }
            // 无报价（券商同步的代码不在行情表内）时保留最后已知值，避免读取路径把数据清空
            if (latestPrice != null) {
                position.setLatestPrice(latestPrice);
                position.setQuoteDate(quoteDate);
                position.setMarketValue(latestPrice.multiply(position.getQuantity()).setScale(4, RoundingMode.HALF_UP));
                if (position.getCostAmount() != null) {
                    position.setUnrealizedProfit(position.getMarketValue().subtract(position.getCostAmount()));
                }
            }
            position.setCalculateTime(LocalDateTime.now());
        }
        positionRepository.saveAll(positions);
    }

    private List<PortfolioPositionVO> buildPositionVOs(UserPortfolio portfolio, List<UserBrokerAccount> accounts) {
        if (accounts.isEmpty()) {
            return List.of();
        }
        Map<Long, String> accountNames = accounts.stream()
                .collect(Collectors.toMap(UserBrokerAccount::getId, UserBrokerAccount::getAccountName));
        List<UserPortfolioPosition> positions = positionRepository.findAllByAccountIdInOrderByMarketValueDesc(accountNames.keySet());
        BigDecimal totalMarketValue = positions.stream()
                .filter(position -> portfolio.getBaseCurrency().equals(position.getCurrency()))
                .map(UserPortfolioPosition::getMarketValue).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal denominator = totalMarketValue;
        return positions.stream().map(position -> {
            PortfolioPositionVO vo = new PortfolioPositionVO();
            vo.setId(position.getId());
            vo.setAccountId(position.getAccountId());
            vo.setAccountName(accountNames.get(position.getAccountId()));
            vo.setAssetType(position.getAssetType());
            vo.setMarket(position.getMarket());
            vo.setAssetCode(position.getAssetCode());
            vo.setAssetName(position.getAssetName());
            vo.setCurrency(position.getCurrency());
            vo.setQuantity(position.getQuantity());
            vo.setAvailableQuantity(position.getAvailableQuantity());
            vo.setCostPrice(position.getCostPrice());
            vo.setKeepCostPrice(position.getKeepCostPrice());
            vo.setCostAmount(position.getCostAmount());
            vo.setLatestPrice(position.getLatestPrice());
            vo.setMarketValue(position.getMarketValue());
            vo.setUnrealizedProfit(position.getUnrealizedProfit());
            // 券商同步源直取接口的盈亏比例（含费用口径更准确）；本地计算源按成本推算
            vo.setUnrealizedProfitRate(position.getIncomeRate() != null ? position.getIncomeRate()
                    : position.getCostAmount() == null || position.getCostAmount().signum() == 0
                    || position.getUnrealizedProfit() == null ? null
                    : position.getUnrealizedProfit().multiply(BigDecimal.valueOf(100))
                    .divide(position.getCostAmount(), 4, RoundingMode.HALF_UP));
            vo.setDayIncome(position.getDayIncome());
            vo.setDayIncomeRate(position.getDayIncomeRate());
            vo.setPositionRatio(position.getMarketValue() == null || denominator.signum() == 0
                    || !portfolio.getBaseCurrency().equals(position.getCurrency()) ? null
                    : position.getMarketValue().multiply(BigDecimal.valueOf(100))
                    .divide(denominator, 4, RoundingMode.HALF_UP));
            vo.setQuoteDate(position.getQuoteDate());
            return vo;
        }).toList();
    }

    private UserPortfolioTrade toTrade(Long accountId, Long batchId, String source, PortfolioTradeSaveReqVO reqVO) {
        UserPortfolioTrade trade = new UserPortfolioTrade();
        trade.setAccountId(accountId);
        trade.setImportBatchId(batchId);
        trade.setAssetType(reqVO.getAssetType().toUpperCase());
        trade.setMarket(StringUtils.upperCase(StringUtils.trimToNull(reqVO.getMarket())));
        trade.setAssetCode(normalizeAssetCode(trade.getAssetType(), trade.getMarket(), reqVO.getAssetCode()));
        trade.setAssetName(StringUtils.trimToNull(reqVO.getAssetName()));
        trade.setTradeType(reqVO.getTradeType().toUpperCase());
        trade.setTradeTime(reqVO.getTradeTime());
        trade.setSettlementDate(reqVO.getSettlementDate());
        trade.setQuantity(reqVO.getQuantity());
        trade.setPrice(reqVO.getPrice());
        trade.setGrossAmount(reqVO.getGrossAmount());
        trade.setCommission(zeroIfNull(reqVO.getCommission()));
        trade.setStampDuty(zeroIfNull(reqVO.getStampDuty()));
        trade.setTransferFee(zeroIfNull(reqVO.getTransferFee()));
        trade.setOtherFee(zeroIfNull(reqVO.getOtherFee()));
        trade.setNetAmount(reqVO.getNetAmount());
        trade.setCurrency(StringUtils.defaultIfBlank(reqVO.getCurrency(), "CNY").toUpperCase());
        trade.setSource(source);
        trade.setSourceTradeId(StringUtils.trimToNull(reqVO.getSourceTradeId()));
        trade.setRemark(StringUtils.trimToNull(reqVO.getRemark()));
        String uniqueSource = StringUtils.defaultIfBlank(trade.getSourceTradeId(),
                String.join("|", trade.getAssetType(), StringUtils.defaultString(trade.getAssetCode()), trade.getTradeType(),
                        trade.getTradeTime().toString(), String.valueOf(trade.getQuantity()), String.valueOf(trade.getPrice()),
                        String.valueOf(trade.getGrossAmount()), String.valueOf(trade.getNetAmount())));
        trade.setDedupKey(DigestUtils.sha256((accountId + "|" + source + "|" + uniqueSource)
                .getBytes(StandardCharsets.UTF_8)));
        return trade;
    }

    private void validateTrade(PortfolioTradeSaveReqVO reqVO) {
        String assetType = StringUtils.upperCase(reqVO.getAssetType());
        String tradeType = StringUtils.upperCase(reqVO.getTradeType());
        if (!ASSET_TYPES.contains(assetType)
                || (!POSITION_IN_TYPES.contains(tradeType) && !POSITION_OUT_TYPES.contains(tradeType)
                && !AMOUNT_ONLY_TYPES.contains(tradeType))) {
            throw ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL.toException();
        }
        boolean positionTrade = POSITION_IN_TYPES.contains(tradeType) || POSITION_OUT_TYPES.contains(tradeType);
        if (positionTrade && (StringUtils.isBlank(reqVO.getAssetCode()) || reqVO.getQuantity() == null
                || reqVO.getQuantity().signum() <= 0)) {
            throw ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL.toException();
        }
        if (positionTrade && !"DIVIDEND_SHARE".equals(tradeType)
                && reqVO.getGrossAmount() == null && (reqVO.getPrice() == null || reqVO.getPrice().signum() < 0)) {
            throw ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL.toException();
        }
    }

    private BigDecimal calculateIncomingCost(UserPortfolioTrade trade) {
        BigDecimal gross = trade.getGrossAmount();
        if (gross == null) {
            gross = trade.getPrice().multiply(trade.getQuantity());
        }
        return gross.abs().add(totalFee(trade));
    }

    private BigDecimal totalFee(UserPortfolioTrade trade) {
        return zeroIfNull(trade.getCommission()).add(zeroIfNull(trade.getStampDuty()))
                .add(zeroIfNull(trade.getTransferFee())).add(zeroIfNull(trade.getOtherFee()));
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String normalizeAssetCode(String assetType, String market, String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        String normalized = code.trim().toLowerCase();
        if ("FUND".equals(assetType) || "BOND".equals(assetType) || "CASH".equals(assetType)) {
            return normalized;
        }
        if (normalized.startsWith("sh") || normalized.startsWith("sz") || normalized.startsWith("bj")) {
            return normalized;
        }
        String prefix = StringUtils.lowerCase(market);
        if (prefix == null || !Set.of("sh", "sz", "bj").contains(prefix)) {
            prefix = normalized.startsWith("6") ? "sh"
                    : (normalized.startsWith("4") || normalized.startsWith("8") || normalized.startsWith("9")) ? "bj" : "sz";
        }
        return prefix + normalized;
    }

    private String plainCode(String code) {
        return code != null && code.length() > 6 ? code.substring(code.length() - 6) : code;
    }

    private String maskAccountNo(String accountNo) {
        if (accountNo.length() <= 4) {
            return "****";
        }
        return "****" + accountNo.substring(accountNo.length() - 4);
    }

    private UserPortfolio getPortfolio(Long portfolioId, Long userId) {
        return portfolioRepository.findByIdAndUserIdAndDeletedFalse(portfolioId, userId)
                .orElseThrow(ExceptionEnum.PORTFOLIO_NOT_FOUND::toException);
    }

    private UserBrokerAccount getAccount(Long accountId, Long userId) {
        return accountRepository.findByIdAndUserIdAndDeletedFalse(accountId, userId)
                .orElseThrow(ExceptionEnum.PORTFOLIO_ACCOUNT_NOT_FOUND::toException);
    }

    private List<UserBrokerAccount> getTargetAccounts(Long portfolioId, Long accountId, Long userId) {
        if (accountId == null) {
            return accountRepository.findAllByPortfolioIdAndUserIdAndDeletedFalseOrderByCreateTimeAsc(portfolioId, userId);
        }
        UserBrokerAccount account = getAccount(accountId, userId);
        if (!Objects.equals(account.getPortfolioId(), portfolioId)) {
            throw ExceptionEnum.PORTFOLIO_ACCOUNT_NOT_FOUND.toException();
        }
        return List.of(account);
    }

    @Transactional(rollbackFor = Exception.class)
    public void generateDailySnapshots() {
        log.info("开始执行每日用户持仓资产快照与回溯...");
        List<UserBrokerAccount> accounts = accountRepository.findAllByDeletedFalse();
        for (UserBrokerAccount account : accounts) {
            try {
                rebuildAccountHistoricalSnapshots(account);
            } catch (Exception e) {
                log.error("生成账户资产快照失败, accountId: {}, error: {}", account.getId(), e.getMessage(), e);
            }
        }
        log.info("每日用户持仓资产快照与回溯完成, 共处理 {} 个账户", accounts.size());
    }

    private void rebuildAccountHistoricalSnapshots(UserBrokerAccount account) {
        List<UserPortfolioTrade> trades = tradeRepository
                .findAllByAccountIdAndStatusOrderByTradeTimeAscIdAsc(account.getId(), "NORMAL");
        UserPortfolio portfolio = portfolioRepository.findById(account.getPortfolioId()).orElse(null);
        String baseCurrency = (portfolio != null && portfolio.getBaseCurrency() != null)
                ? portfolio.getBaseCurrency() : "CNY";

        BigDecimal currentCash = cashRepository.findByAccountIdAndCurrency(account.getId(), baseCurrency)
                .map(UserPortfolioCash::getTotalBalance).orElse(BigDecimal.ZERO);

        if (trades.isEmpty()) {
            accountSnapshotRepository.deleteByAccountId(account.getId());
            accountSnapshotRepository.flush();
            if (currentCash.signum() > 0) {
                UserPortfolioAccountSnapshot snapshot = new UserPortfolioAccountSnapshot();
                snapshot.setAccountId(account.getId());
                snapshot.setSnapshotDate(LocalDate.now());
                snapshot.setCurrency(baseCurrency);
                snapshot.setCashAmount(currentCash);
                snapshot.setMarketValue(BigDecimal.ZERO);
                snapshot.setTotalAsset(currentCash);
                snapshot.setCostAmount(BigDecimal.ZERO);
                snapshot.setUnrealizedProfit(BigDecimal.ZERO);
                snapshot.setUnpricedAssetCount(0);
                accountSnapshotRepository.save(snapshot);
                accountSnapshotRepository.flush();
            }
            return;
        }

        LocalDate startDate = trades.get(0).getTradeTime().toLocalDate();
        LocalDate endDate = LocalDate.now();
        if (startDate.isAfter(endDate)) {
            startDate = endDate;
        }

        List<LocalDate> dbTradeDates = stockQuoteHistoryRepository
                .findTradeDatesBetween(startDate.toString(), endDate.toString()).stream()
                .map(LocalDate::parse)
                .toList();
        Set<LocalDate> dateSet = new TreeSet<>(dbTradeDates);
        for (UserPortfolioTrade t : trades) {
            LocalDate d = t.getTradeTime().toLocalDate();
            if (!d.isAfter(endDate)) {
                dateSet.add(d);
            }
        }
        dateSet.add(endDate);
        List<LocalDate> tradeDates = new ArrayList<>(dateSet);

        List<String> quoteCodes = trades.stream()
                .filter(t -> "STOCK".equals(t.getAssetType()) || "ETF".equals(t.getAssetType()))
                .map(UserPortfolioTrade::getAssetCode)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, Map<LocalDate, BigDecimal>> historyCloseMap = new HashMap<>();
        if (!quoteCodes.isEmpty()) {
            List<StockQuoteHistory> historyList = stockQuoteHistoryRepository
                    .findByCodeInAndTradeDateBetweenOrderByTradeDateAsc(
                            quoteCodes, startDate.toString(), endDate.toString());
            for (StockQuoteHistory h : historyList) {
                if (h.getCode() != null && h.getTradeDate() != null && h.getClosePrice() != null) {
                    historyCloseMap.computeIfAbsent(h.getCode(), k -> new HashMap<>())
                            .put(LocalDate.parse(h.getTradeDate()), h.getClosePrice());
                }
            }
        }
        Map<String, StockQuote> latestQuoteMap = quoteCodes.isEmpty() ? Map.of()
                : stockQuoteRepository.findByCodeIn(quoteCodes).stream()
                .collect(Collectors.toMap(StockQuote::getCode, q -> q, (a, b) -> a));

        Map<String, UserPortfolioPosition> positionMap = new HashMap<>();
        Map<String, BigDecimal> lastKnownPriceMap = new HashMap<>();
        int tradeIdx = 0;
        int totalTrades = trades.size();

        List<UserPortfolioAccountSnapshot> snapshots = new ArrayList<>();

        for (LocalDate date : tradeDates) {
            while (tradeIdx < totalTrades) {
                UserPortfolioTrade trade = trades.get(tradeIdx);
                if (trade.getTradeTime().toLocalDate().isAfter(date)) {
                    break;
                }
                tradeIdx++;
                if (!POSITION_IN_TYPES.contains(trade.getTradeType()) && !POSITION_OUT_TYPES.contains(trade.getTradeType())) {
                    continue;
                }
                String key = trade.getAssetType() + ":" + trade.getAssetCode();
                UserPortfolioPosition position = positionMap.computeIfAbsent(key, ignored -> {
                    UserPortfolioPosition value = new UserPortfolioPosition();
                    value.setAccountId(account.getId());
                    value.setAssetType(trade.getAssetType());
                    value.setMarket(trade.getMarket());
                    value.setAssetCode(trade.getAssetCode());
                    value.setAssetName(trade.getAssetName());
                    value.setCurrency(trade.getCurrency());
                    value.setQuantity(BigDecimal.ZERO);
                    value.setCostAmount(BigDecimal.ZERO);
                    return value;
                });
                BigDecimal quantity = trade.getQuantity();
                if (POSITION_IN_TYPES.contains(trade.getTradeType())) {
                    position.setQuantity(position.getQuantity().add(quantity));
                    if (!"DIVIDEND_SHARE".equals(trade.getTradeType())) {
                        position.setCostAmount(position.getCostAmount().add(calculateIncomingCost(trade)));
                    }
                } else {
                    BigDecimal reducedCost = position.getQuantity().signum() == 0 ? BigDecimal.ZERO
                            : position.getCostAmount().multiply(quantity)
                            .divide(position.getQuantity(), 8, RoundingMode.HALF_UP);
                    position.setQuantity(position.getQuantity().subtract(quantity));
                    position.setCostAmount(position.getCostAmount().subtract(reducedCost));
                }
            }

            for (String code : quoteCodes) {
                Map<LocalDate, BigDecimal> dateMap = historyCloseMap.get(code);
                if (dateMap != null && dateMap.containsKey(date)) {
                    lastKnownPriceMap.put(code, dateMap.get(date));
                }
            }

            BigDecimal dayMarketValue = BigDecimal.ZERO;
            BigDecimal dayCostAmount = BigDecimal.ZERO;
            int unpricedCount = 0;

            for (UserPortfolioPosition pos : positionMap.values()) {
                if (pos.getQuantity().signum() <= 0) {
                    continue;
                }
                if (!baseCurrency.equals(pos.getCurrency())) {
                    continue;
                }
                dayCostAmount = dayCostAmount.add(pos.getCostAmount());
                BigDecimal price = null;
                Map<LocalDate, BigDecimal> dateMap = historyCloseMap.get(pos.getAssetCode());
                if (dateMap != null) {
                    price = dateMap.get(date);
                }
                if (price == null) {
                    price = lastKnownPriceMap.get(pos.getAssetCode());
                }
                if (price == null && date.equals(LocalDate.now())) {
                    StockQuote q = latestQuoteMap.get(pos.getAssetCode());
                    if (q != null) {
                        price = q.getLatestPrice();
                    }
                }
                if (price != null) {
                    dayMarketValue = dayMarketValue.add(price.multiply(pos.getQuantity()).setScale(4, RoundingMode.HALF_UP));
                } else {
                    unpricedCount++;
                }
            }

            BigDecimal cashAtDate = currentCash.subtract(sumNetCashAfterDate(trades, date));
            BigDecimal dayTotalAsset = dayMarketValue.add(cashAtDate);
            BigDecimal dayProfit = dayMarketValue.subtract(dayCostAmount);

            UserPortfolioAccountSnapshot snapshot = new UserPortfolioAccountSnapshot();
            snapshot.setAccountId(account.getId());
            snapshot.setSnapshotDate(date);
            snapshot.setCurrency(baseCurrency);
            snapshot.setCashAmount(cashAtDate);
            snapshot.setMarketValue(dayMarketValue);
            snapshot.setTotalAsset(dayTotalAsset);
            snapshot.setCostAmount(dayCostAmount);
            snapshot.setUnrealizedProfit(dayProfit);
            snapshot.setUnpricedAssetCount(unpricedCount);
            snapshots.add(snapshot);
        }

        accountSnapshotRepository.deleteByAccountId(account.getId());
        accountSnapshotRepository.flush();
        if (!snapshots.isEmpty()) {
            accountSnapshotRepository.saveAll(snapshots);
            accountSnapshotRepository.flush();
        }
    }

    private BigDecimal sumNetCashAfterDate(List<UserPortfolioTrade> trades, LocalDate date) {
        BigDecimal sum = BigDecimal.ZERO;
        for (UserPortfolioTrade trade : trades) {
            LocalDate tradeDate = trade.getTradeTime().toLocalDate();
            if (tradeDate.isAfter(date)) {
                sum = sum.add(calculateTradeNetCashDelta(trade));
            }
        }
        return sum;
    }

    private BigDecimal calculateTradeNetCashDelta(UserPortfolioTrade trade) {
        String type = trade.getTradeType();
        BigDecimal gross = trade.getGrossAmount() != null ? trade.getGrossAmount().abs()
                : (trade.getPrice() != null && trade.getQuantity() != null
                ? trade.getPrice().multiply(trade.getQuantity()).abs() : BigDecimal.ZERO);
        BigDecimal fee = totalFee(trade);
        BigDecimal netAmount = trade.getNetAmount() != null ? trade.getNetAmount().abs() : null;

        if ("BUY".equals(type) || "BUY_IN".equals(type) || "SUBSCRIBE".equals(type)) {
            BigDecimal out = netAmount != null ? netAmount : gross.add(fee);
            return out.negate();
        } else if ("SELL".equals(type) || "SELL_OUT".equals(type) || "REDEEM".equals(type)) {
            BigDecimal in = netAmount != null ? netAmount : gross.subtract(fee);
            return in;
        } else if ("DEPOSIT".equals(type) || "CASH_DEPOSIT".equals(type)
                || "DIVIDEND_CASH".equals(type) || "INTEREST".equals(type)) {
            BigDecimal in = netAmount != null ? netAmount : gross.subtract(fee);
            return in;
        } else if ("WITHDRAW".equals(type) || "CASH_WITHDRAW".equals(type)
                || "FEE".equals(type) || "TAX".equals(type)) {
            BigDecimal out = netAmount != null ? netAmount : gross.add(fee);
            return out.negate();
        } else if ("POSITION_INIT".equals(type) || "TRANSFER_IN".equals(type) || "TRANSFER_OUT".equals(type)
                || "POSITION_TRANSFER_IN".equals(type) || "POSITION_TRANSFER_OUT".equals(type)
                || "DIVIDEND_SHARE".equals(type)) {
            if (fee.signum() > 0) {
                return fee.negate();
            }
            return BigDecimal.ZERO;
        }
        return BigDecimal.ZERO;
    }

}
