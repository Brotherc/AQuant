package com.brotherc.aquant.modelconfig.controller;

import com.brotherc.aquant.common.model.dto.ResponseDTO;
import com.brotherc.aquant.modelconfig.model.vo.EntityIdReqVO;
import com.brotherc.aquant.modelconfig.model.vo.ModelCreateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.ModelRespVO;
import com.brotherc.aquant.modelconfig.model.vo.ModelTestRespVO;
import com.brotherc.aquant.modelconfig.model.vo.ModelUpdateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.ProviderCreateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.ProviderRespVO;
import com.brotherc.aquant.modelconfig.model.vo.ProviderUpdateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.RuntimeModelRespVO;
import com.brotherc.aquant.modelconfig.service.ModelConfigService;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "AI模型管理")
@RestController
@RequiredArgsConstructor
@RequestMapping("/modelConfig")
public class ModelConfigController {

    private final ModelConfigService modelConfigService;

    @Operation(summary = "查询当前用户的模型供应商列表")
    @GetMapping("/provider/list")
    public ResponseDTO<List<ProviderRespVO>> listProviders(
            @Parameter(description = "是否为系统内置供应商：true 仅查默认供应商，false 仅查自定义供应商，不传查全部")
            @RequestParam(required = false) Boolean builtin
    ) {
        return ResponseDTO.success(modelConfigService.listProviders(builtin));
    }

    @Operation(summary = "创建模型供应商")
    @PostMapping("/provider/create")
    public ResponseDTO<ProviderRespVO> createProvider(@RequestBody @Valid ProviderCreateReqVO reqVO) {
        return ResponseDTO.success(modelConfigService.createProvider(reqVO));
    }

    @Operation(summary = "更新模型供应商")
    @PostMapping("/provider/update")
    public ResponseDTO<ProviderRespVO> updateProvider(@RequestBody @Valid ProviderUpdateReqVO reqVO) {
        return ResponseDTO.success(modelConfigService.updateProvider(reqVO));
    }

    @Operation(summary = "删除模型供应商及其关联模型")
    @PostMapping("/provider/delete")
    public ResponseDTO<Void> deleteProvider(@RequestBody @Valid EntityIdReqVO reqVO) {
        modelConfigService.deleteProvider(reqVO.getId());
        return ResponseDTO.success();
    }

    @Operation(summary = "查询当前用户的模型列表")
    @GetMapping("/model/list")
    public ResponseDTO<List<ModelRespVO>> listModels(
            @Parameter(description = "模型供应商 ID，不传则查询当前用户的全部模型")
            @RequestParam(required = false) Integer providerId
    ) {
        return ResponseDTO.success(modelConfigService.listModels(providerId));
    }

    @Operation(summary = "同步并持久化指定供应商下的可用对话模型")
    @PostMapping("/model/sync")
    public ResponseDTO<List<ModelRespVO>> syncProviderModels(@RequestBody @Valid EntityIdReqVO reqVO) {
        return ResponseDTO.success(modelConfigService.syncProviderModels(reqVO.getId()));
    }

    @Operation(summary = "创建模型")
    @PostMapping("/model/create")
    public ResponseDTO<ModelRespVO> createModel(@RequestBody @Valid ModelCreateReqVO reqVO) {
        return ResponseDTO.success(modelConfigService.createModel(reqVO));
    }

    @Operation(summary = "更新模型")
    @PostMapping("/model/update")
    public ResponseDTO<ModelRespVO> updateModel(@RequestBody @Valid ModelUpdateReqVO reqVO) {
        return ResponseDTO.success(modelConfigService.updateModel(reqVO));
    }

    @Operation(summary = "删除模型")
    @PostMapping("/model/delete")
    public ResponseDTO<Void> deleteModel(@RequestBody @Valid EntityIdReqVO reqVO) {
        modelConfigService.deleteModel(reqVO.getId());
        return ResponseDTO.success();
    }

    @Operation(summary = "测试模型基础连通性")
    @PostMapping("/model/test")
    public ResponseDTO<ModelTestRespVO> testModel(@RequestBody @Valid EntityIdReqVO reqVO) {
        return ResponseDTO.success(modelConfigService.testModel(reqVO.getId()));
    }

    @Hidden
    @GetMapping("/internal/runtime")
    public ResponseDTO<RuntimeModelRespVO> getRuntimeModel(
            @RequestParam Integer modelId,
            @RequestHeader(value = "X-AQuant-Internal-Key", required = false) String internalKey
    ) {
        return ResponseDTO.success(modelConfigService.getRuntimeModel(modelId, internalKey));
    }

}
