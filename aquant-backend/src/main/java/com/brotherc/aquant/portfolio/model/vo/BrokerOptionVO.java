package com.brotherc.aquant.portfolio.model.vo;

import com.brotherc.aquant.portfolio.enums.BrokerAccountType;
import com.brotherc.aquant.portfolio.enums.BrokerInstitution;
import com.brotherc.aquant.portfolio.enums.BrokerSyncMode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "券商及基金平台选项")
public class BrokerOptionVO {

    @Schema(description = "券商代码")
    private String code;

    @Schema(description = "券商名称")
    private String name;

    @Schema(description = "机构分组分类（证券公司 / 场外基金平台）")
    private String category;

    @Schema(description = "默认账户类型")
    private String defaultAccountType;

    @Schema(description = "支持的账户类型列表")
    private List<String> accountTypes;

    @Schema(description = "默认同步方式")
    private String defaultSyncMode;

    @Schema(description = "支持的同步方式列表")
    private List<String> syncModes;

    public static BrokerOptionVO from(BrokerInstitution institution) {
        BrokerOptionVO vo = new BrokerOptionVO();
        vo.setCode(institution.getCode());
        vo.setName(institution.getName());
        vo.setCategory(institution.getCategory());
        vo.setDefaultAccountType(institution.getDefaultAccountType().getCode());
        vo.setAccountTypes(institution.getAccountTypes().stream().map(BrokerAccountType::getCode).toList());
        vo.setDefaultSyncMode(institution.getDefaultSyncMode().getCode());
        vo.setSyncModes(institution.getSyncModes().stream().map(BrokerSyncMode::getCode).toList());
        return vo;
    }

}
