package com.brotherc.aquant.sync.controller;

import com.brotherc.aquant.common.model.dto.ResponseDTO;
import com.brotherc.aquant.fund.enums.FundSyncScopeEnum;
import com.brotherc.aquant.fund.model.vo.StockFundSyncReqVO;
import com.brotherc.aquant.sync.service.StockSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@Tag(name = "股票数据同步")
@RestController
@RequiredArgsConstructor
@RequestMapping("/stockSync")
public class StockSyncController {

    private final StockSyncService stockSyncService;

    @Operation(summary = "获取最新同步时间【股票行情数据】")
    @GetMapping("/stockDailyLatest")
    public ResponseDTO<String> getStockDailyLatest() {
        return ResponseDTO.success(stockSyncService.getStockDailyLatest());
    }

    @Operation(summary = "获取最新同步时间【股票板块行情数据】")
    @GetMapping("/stockBoardIndustryLatest")
    public ResponseDTO<String> getStockBoardIndustryLatest() {
        return ResponseDTO.success(stockSyncService.getStockBoardIndustryLatest());
    }

    @Operation(summary = "获取最新同步时间【基金数据】")
    @GetMapping("/stockFundInfoLatest")
    public ResponseDTO<String> getStockFundInfoLatest() {
        return ResponseDTO.success(stockSyncService.getStockFundInfoLatest());
    }

    @Operation(summary = "获取基金同步范围配置")
    @GetMapping("/fundSyncScopes")
    public ResponseDTO<List<FundSyncScopeEnum>> getFundSyncScopes() {
        return ResponseDTO.success(stockSyncService.getFundSyncScopes());
    }

    @Operation(summary = "更新基金同步范围配置")
    @PostMapping("/fundSyncScopes")
    public ResponseDTO<List<FundSyncScopeEnum>> updateFundSyncScopes(@RequestBody StockFundSyncReqVO reqVO) {
        return ResponseDTO.success(stockSyncService.updateFundSyncScopes(reqVO == null ? null : reqVO.getScopes()));
    }

}
