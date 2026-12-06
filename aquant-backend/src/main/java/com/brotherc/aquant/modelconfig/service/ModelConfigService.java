package com.brotherc.aquant.modelconfig.service;

import com.brotherc.aquant.common.exception.BusinessException;
import com.brotherc.aquant.common.exception.ExceptionEnum;
import com.brotherc.aquant.common.utils.AesUtils;
import com.brotherc.aquant.common.utils.DigestUtils;
import com.brotherc.aquant.common.utils.JsonUtils;
import com.brotherc.aquant.common.utils.ParamUtils;
import com.brotherc.aquant.common.utils.UrlUtils;
import com.brotherc.aquant.common.utils.UserContext;
import com.brotherc.aquant.modelconfig.entity.AiModelConfig;
import com.brotherc.aquant.modelconfig.entity.AiModelProvider;
import com.brotherc.aquant.modelconfig.enums.ApiMode;
import com.brotherc.aquant.modelconfig.enums.ProviderType;
import com.brotherc.aquant.modelconfig.model.vo.ModelCreateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.ModelRespVO;
import com.brotherc.aquant.modelconfig.model.vo.ModelTestRespVO;
import com.brotherc.aquant.modelconfig.model.vo.ModelUpdateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.ProviderCreateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.ProviderRespVO;
import com.brotherc.aquant.modelconfig.model.vo.ProviderUpdateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.RuntimeModelRespVO;
import com.brotherc.aquant.modelconfig.repository.AiModelConfigRepository;
import com.brotherc.aquant.modelconfig.repository.AiModelProviderRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class ModelConfigService {

    private static final String INTERNAL_KEY_NAMESPACE = "aquant-internal-runtime:";
    private static final int DEFAULT_REQUEST_TIMEOUT_SECONDS = 60;

    private static final List<String> NON_TEXT_MODEL_MARKERS = List.of(
            "embedding",
            "moderation",
            "whisper",
            "transcribe",
            "tts",
            "dall-e",
            "image",
            "imagen",
            "realtime",
            "audio",
            "babbage",
            "davinci",
            "sora",
            "veo",
            "aqa",
            "rerank",
            "paraformer",
            "cosyvoice",
            "sambert",
            "wanx",
            "cogview",
            "cogvideo"
    );

    private static final List<String> REASONING_MODEL_MARKERS = List.of(
            "reasoner",
            "reasoning",
            "deepseek-r1",
            "qwq",
            "thinking",
            "glm-z1"
    );

    @Value("${aquant.ai.credential-aes-key}")
    private String credentialAesKey;

    private final AiModelProviderRepository providerRepository;
    private final AiModelConfigRepository modelRepository;
    private final OkHttpClient okHttpClient;
    private final ObjectMapper objectMapper;

    /**
     * 按类别查询当前用户的模型供应商列表，同时聚合统计每个供应商下的模型数量。
     *
     * @param builtin {@code true} 仅查系统内置供应商（缺失则自动初始化），{@code false} 仅查自定义供应商，{@code null} 查全部
     * @return 模型供应商响应列表
     */
    @Transactional(rollbackFor = Exception.class)
    public List<ProviderRespVO> listProviders(Boolean builtin) {
        Long userId = UserContext.requireCurrentUserId();
        List<AiModelProvider> providers;
        if (Boolean.FALSE.equals(builtin)) {
            // 仅查自定义供应商，跳过内置供应商初始化
            providers = providerRepository.findByUserIdAndProviderTypeOrderByCreatedAtAsc(
                    userId, ProviderType.OPENAI_COMPATIBLE.name()
            );
        } else {
            // 确保当前用户已拥有全部系统内置供应商（缺失则自动补齐，已有则同步最新默认名称与API地址）
            providers = ensureBuiltinProviders(userId, builtin == null);
        }
        if (providers.isEmpty()) {
            return List.of();
        }
        // 按供应商 ID 分组统计当前用户已配置的模型数量
        Map<Integer, Long> countMap = new HashMap<>();
        for (Object[] row : modelRepository.countModelsGroupByProviderId(userId)) {
            Integer providerId = (Integer) row[0];
            Long count = ((Number) row[1]).longValue();
            countMap.put(providerId, count);
        }
        // 组装供应商响应对象并回填模型数量
        return providers.stream()
                .map(p -> ProviderRespVO.from(p, countMap.getOrDefault(p.getId(), 0L)))
                .toList();
    }

    /**
     * 确保当前用户已初始化全部系统内置供应商（缺失则自动创建，已存在则同步最新官方默认名称与 Base URL），
     * 并按内置供应商预设顺序返回结果列表。
     *
     * @param userId        当前用户 ID
     * @param includeCustom 是否在返回结果中追加用户自定义供应商列表
     * @return 按展示顺序排列的供应商实体列表
     */
    private List<AiModelProvider> ensureBuiltinProviders(Long userId, boolean includeCustom) {
        List<AiModelProvider> existing = providerRepository.findByUserIdOrderByCreatedAtAsc(userId);
        // 拆分为内置供应商映射与自定义供应商列表，同时记录已占用名称（小写）用于重名避让
        Map<ProviderType, AiModelProvider> builtinMap = new EnumMap<>(ProviderType.class);
        List<AiModelProvider> customList = new ArrayList<>();
        Set<String> usedNames = new HashSet<>();

        for (AiModelProvider item : existing) {
            usedNames.add(item.getName().toLowerCase(Locale.ROOT));
            ProviderType type = ProviderType.fromValue(item.getProviderType());
            if (type != null && Boolean.TRUE.equals(type.getBuiltin())) {
                builtinMap.putIfAbsent(type, item);
            } else {
                customList.add(item);
            }
        }

        // 逐个检查系统内置供应商：缺失则懒初始化，已存在则校正默认 Base URL 与展示名称
        List<AiModelProvider> toSave = new ArrayList<>();
        for (ProviderType builtinType : ProviderType.BUILTIN_TYPES) {
            AiModelProvider provider = builtinMap.get(builtinType);
            if (provider == null) {
                AiModelProvider created = new AiModelProvider();
                created.setUserId(userId);
                created.setName(allocateUniqueBuiltinName(builtinType.getDisplayName(), usedNames));
                created.setProviderType(builtinType.name());
                created.setBaseUrl(builtinType.getDefaultBaseUrl());
                toSave.add(created);
                builtinMap.put(builtinType, created);
            } else {
                boolean dirty = false;
                if (!builtinType.getDefaultBaseUrl().equals(provider.getBaseUrl())) {
                    provider.setBaseUrl(builtinType.getDefaultBaseUrl());
                    dirty = true;
                }
                String targetName = builtinType.getDisplayName();
                if (!targetName.equals(provider.getName())
                        && !usedNames.contains(targetName.toLowerCase(Locale.ROOT))) {
                    usedNames.remove(provider.getName().toLowerCase(Locale.ROOT));
                    provider.setName(targetName);
                    usedNames.add(targetName.toLowerCase(Locale.ROOT));
                    dirty = true;
                }
                if (dirty) {
                    toSave.add(provider);
                }
            }
        }

        // 仅在有新增或字段校正时才批量落库
        if (!toSave.isEmpty()) {
            providerRepository.saveAllAndFlush(toSave);
        }

        // 按 BUILTIN_TYPES 固定顺序组装返回列表，按需在末尾追加自定义供应商
        List<AiModelProvider> ordered = new ArrayList<>(
                ProviderType.BUILTIN_TYPES.size() + (includeCustom ? customList.size() : 0)
        );
        for (ProviderType builtinType : ProviderType.BUILTIN_TYPES) {
            ordered.add(builtinMap.get(builtinType));
        }
        if (includeCustom) {
            ordered.addAll(customList);
        }
        return ordered;
    }

    private static String allocateUniqueBuiltinName(String preferredName, Set<String> usedNames) {
        String candidate = preferredName;
        int suffix = 2;
        while (usedNames.contains(candidate.toLowerCase(Locale.ROOT))) {
            candidate = preferredName + " (" + suffix + ")";
            suffix++;
        }
        usedNames.add(candidate.toLowerCase(Locale.ROOT));
        return candidate;
    }

    @Transactional(rollbackFor = Exception.class)
    public ProviderRespVO createProvider(ProviderCreateReqVO reqVO) {
        Long userId = UserContext.requireCurrentUserId();
        String name = reqVO.getName().trim();
        String baseUrl = UrlUtils.validatePublicHttpsUrl(reqVO.getBaseUrl().trim());
        String apiKey = reqVO.getApiKey().trim();
        if (ProviderType.isReservedBuiltinName(name) || providerRepository.existsByUserIdAndName(userId, name)) {
            throw ExceptionEnum.MODEL_PROVIDER_NAME_DUPLICATE.toException();
        }

        AiModelProvider provider = new AiModelProvider();
        provider.setUserId(userId);
        provider.setName(name);
        provider.setProviderType(ProviderType.OPENAI_COMPATIBLE.name());
        provider.setBaseUrl(baseUrl);
        applyApiKey(provider, apiKey);

        AiModelProvider saved = providerRepository.save(provider);
        return ProviderRespVO.from(saved, 0L);
    }

    @Transactional(rollbackFor = Exception.class)
    public ProviderRespVO updateProvider(ProviderUpdateReqVO reqVO) {
        Long userId = UserContext.requireCurrentUserId();
        AiModelProvider provider = getOwnedProvider(userId, reqVO.getId());
        ProviderType currentType = ProviderType.fromValue(provider.getProviderType());

        if (Boolean.TRUE.equals(currentType.getBuiltin())) {
            // 内置供应商锁定官方固定名称与默认API地址，仅允许配置或更新 API 密钥
            provider.setBaseUrl(currentType.getDefaultBaseUrl());
            if (!currentType.getDisplayName().equals(provider.getName())
                    && !providerRepository.existsByUserIdAndNameAndIdNot(userId, currentType.getDisplayName(), provider.getId())
            ) {
                provider.setName(currentType.getDisplayName());
            }
            if (StringUtils.isNotBlank(reqVO.getApiKey())) {
                applyApiKey(provider, reqVO.getApiKey());
            }
        } else {
            // 自定义供应商支持修改名称、API地址与 API 密钥
            if (reqVO.getName() != null) {
                String name = ParamUtils.normalizeRequiredText(reqVO.getName(), "名称不能为空");
                if (ProviderType.isReservedBuiltinName(name)
                        || providerRepository.existsByUserIdAndNameAndIdNot(userId, name, provider.getId())) {
                    throw ExceptionEnum.MODEL_PROVIDER_NAME_DUPLICATE.toException();
                }
                provider.setName(name);
            }
            String candidateBaseUrl = ParamUtils.normalizeRequiredText(
                    reqVO.getBaseUrl() != null ? reqVO.getBaseUrl() : provider.getBaseUrl(),
                    "API地址不能为空"
            );
            if (reqVO.getBaseUrl() != null) {
                String validatedBaseUrl = UrlUtils.validatePublicHttpsUrl(candidateBaseUrl);
                provider.setBaseUrl(validatedBaseUrl);
            }

            if (StringUtils.isNotBlank(reqVO.getApiKey())) {
                applyApiKey(provider, reqVO.getApiKey());
            }
        }

        AiModelProvider saved = providerRepository.save(provider);
        return ProviderRespVO.from(saved);
    }

    private void applyApiKey(AiModelProvider provider, String rawApiKey) {
        String normalized = rawApiKey.trim();
        if (normalized.isEmpty()) {
            return;
        }
        try {
            provider.setApiKeyEncrypted(AesUtils.encrypt(normalized, credentialAesKey));
        } catch (RuntimeException e) {
            throw ExceptionEnum.MODEL_CREDENTIAL_KEY_INVALID.toFormattedException(e.getMessage());
        }
        provider.setApiKeyHint(normalized.length() >= 4
                ? "****" + normalized.substring(normalized.length() - 4)
                : "****");
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteProvider(Integer providerId) {
        Long userId = UserContext.requireCurrentUserId();
        AiModelProvider provider = getOwnedProvider(userId, providerId);
        ProviderType providerType = ProviderType.fromValue(provider.getProviderType());
        if (Boolean.TRUE.equals(providerType.getBuiltin())) {
            throw ExceptionEnum.MODEL_BUILTIN_PROVIDER_IMMUTABLE.toFormattedException("内置供应商不支持删除");
        }
        modelRepository.deleteByProviderIdAndUserId(provider.getId(), userId);
        providerRepository.delete(provider);
    }

    public List<ModelRespVO> listModels(Integer providerId) {
        Long userId = UserContext.requireCurrentUserId();
        if (providerId != null) {
            AiModelProvider provider = getOwnedProvider(userId, providerId);
            List<AiModelConfig> models = modelRepository.findByUserIdAndProviderIdOrderByCreatedAtAsc(
                    userId,
                    provider.getId()
            );
            return models.stream()
                    .map(m -> ModelRespVO.from(m, provider))
                    .toList();
        }
        List<AiModelConfig> models = modelRepository.findByUserIdOrderByCreatedAtAsc(userId);
        if (models.isEmpty()) {
            return List.of();
        }
        Map<Integer, AiModelProvider> providerMap = new HashMap<>();
        for (AiModelProvider provider : providerRepository.findByUserIdOrderByCreatedAtAsc(userId)) {
            providerMap.put(provider.getId(), provider);
        }
        return models.stream()
                .filter(m -> providerMap.containsKey(m.getProviderId()))
                .map(m -> ModelRespVO.from(m, providerMap.get(m.getProviderId())))
                .toList();
    }

    List<String> listAvailableModels(Integer providerId) {
        Long userId = UserContext.requireCurrentUserId();
        AiModelProvider provider = getOwnedProvider(userId, providerId);
        if (StringUtils.isBlank(provider.getApiKeyEncrypted())) {
            throw ExceptionEnum.MODEL_PROVIDER_API_KEY_REQUIRED.toException();
        }
        ProviderType providerType = ProviderType.fromValue(provider.getProviderType());
        validateResolvedAddress(provider.getBaseUrl(), providerType);
        String apiKey = decryptApiKey(provider);

        String url = UrlUtils.stripTrailingSlash(provider.getBaseUrl()) + "/models";
        OkHttpClient client = okHttpClient.newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build();

        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + (StringUtils.isBlank(apiKey) ? "not-required" : apiKey))
                .header("Accept", "application/json")
                .get()
                .build();

        try (Response response = client.newCall(request).execute()) {
            String bodyText = readBodyText(response.body());
            if (!response.isSuccessful()) {
                throw ExceptionEnum.MODEL_PROVIDER_REQUEST_FAILED
                        .toFormattedException(extractRemoteError(response.code(), bodyText));
            }
            JsonNode root = objectMapper.readTree(bodyText);
            JsonNode dataNode = root.path("data");
            Set<String> modelIds = new HashSet<>();
            if (dataNode.isArray()) {
                for (JsonNode item : dataNode) {
                    JsonNode idNode = item.get("id");
                    if (idNode != null && idNode.isTextual()) {
                        String id = idNode.asText().trim();
                        if (!id.isEmpty()) {
                            modelIds.add(id);
                        }
                    }
                }
            }
            return modelIds.stream()
                    .sorted(Comparator.comparing((String s) -> s.toLowerCase(Locale.ROOT))
                            .thenComparing(Comparator.naturalOrder()))
                    .toList();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw ExceptionEnum.MODEL_PROVIDER_REQUEST_FAILED.toFormattedException(safeErrorMessage(e));
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public List<ModelRespVO> syncProviderModels(Integer providerId) {
        Long userId = UserContext.requireCurrentUserId();
        AiModelProvider provider = getOwnedProvider(userId, providerId);
        ProviderType providerType = ProviderType.fromValue(provider.getProviderType());

        List<String> remoteModelIds = listAvailableModels(providerId);
        List<String> filteredIds = remoteModelIds.stream().filter(ModelConfigService::isTextChatModel).toList();
        List<String> targetModelNames = (!filteredIds.isEmpty() || remoteModelIds.isEmpty()) ? filteredIds : remoteModelIds;

        List<AiModelConfig> existingModels = modelRepository.findByUserIdAndProviderIdOrderByCreatedAtAsc(userId, provider.getId());
        Map<String, AiModelConfig> existingByName = new HashMap<>();
        for (AiModelConfig item : existingModels) {
            existingByName.put(item.getModelName(), item);
        }

        // 内置供应商由远端接口全量托管，清理已下线的模型；自定义供应商仅增量补齐，避免误删手动添加的模型
        if (Boolean.TRUE.equals(providerType.getBuiltin())) {
            Set<String> targetSet = new HashSet<>(targetModelNames);
            List<AiModelConfig> toDelete = existingModels.stream()
                    .filter(item -> !targetSet.contains(item.getModelName()))
                    .toList();
            if (!toDelete.isEmpty()) {
                modelRepository.deleteAllInBatch(toDelete);
            }
        }

        List<AiModelConfig> toInsert = new ArrayList<>();
        for (String modelName : targetModelNames) {
            if (!existingByName.containsKey(modelName)) {
                AiModelConfig model = new AiModelConfig();
                model.setUserId(userId);
                model.setProviderId(provider.getId());
                model.setModelName(modelName);
                model.setApiMode(providerType.getDefaultApiMode().name());
                applyInferredCapabilities(model, providerType, modelName, null);
                toInsert.add(model);
            }
        }
        if (!toInsert.isEmpty()) {
            modelRepository.saveAllAndFlush(toInsert);
        }

        List<AiModelConfig> finalModels = modelRepository.findByUserIdAndProviderIdOrderByCreatedAtAsc(userId, provider.getId());

        return finalModels.stream().map(m -> ModelRespVO.from(m, provider)).toList();
    }

    private static boolean isTextChatModel(String modelName) {
        if (StringUtils.isBlank(modelName)) {
            return false;
        }
        String normalized = modelName.trim().toLowerCase(Locale.ROOT);
        return NON_TEXT_MODEL_MARKERS.stream().noneMatch(normalized::contains);
    }

    @Transactional(rollbackFor = Exception.class)
    public ModelRespVO createModel(ModelCreateReqVO reqVO) {
        Long userId = UserContext.requireCurrentUserId();
        AiModelProvider provider = getOwnedProvider(userId, reqVO.getProviderId());
        ProviderType providerType = ProviderType.fromValue(provider.getProviderType());
        if (Boolean.TRUE.equals(providerType.getBuiltin())) {
            throw ExceptionEnum.MODEL_BUILTIN_PROVIDER_IMMUTABLE.toFormattedException("默认供应商的模型由系统自动同步，无需手动新增");
        }
        String modelName = reqVO.getModelName().trim();

        if (modelRepository.existsByUserIdAndProviderIdAndModelName(userId, provider.getId(), modelName)) {
            throw ExceptionEnum.MODEL_CONFIG_DUPLICATE.toException();
        }

        AiModelConfig model = new AiModelConfig();
        model.setUserId(userId);
        model.setProviderId(provider.getId());
        model.setModelName(modelName);
        model.setApiMode(providerType.getDefaultApiMode().name());
        applyInferredCapabilities(model, providerType, modelName, null);

        AiModelConfig saved = modelRepository.save(model);
        return ModelRespVO.from(saved, provider);
    }

    @Transactional(rollbackFor = Exception.class)
    public ModelRespVO updateModel(ModelUpdateReqVO reqVO) {
        Long userId = UserContext.requireCurrentUserId();
        AiModelConfig model = getOwnedModel(userId, reqVO.getId());
        AiModelProvider provider = getOwnedProvider(userId, model.getProviderId());
        ProviderType providerType = ProviderType.fromValue(provider.getProviderType());
        if (Boolean.TRUE.equals(providerType.getBuiltin())) {
            throw ExceptionEnum.MODEL_BUILTIN_PROVIDER_IMMUTABLE
                    .toFormattedException("默认供应商的模型由系统自动同步，不支持手动编辑");
        }

        String nextModelName = reqVO.getModelName().trim();
        if (modelRepository.existsByUserIdAndProviderIdAndModelNameAndIdNot(
                userId, model.getProviderId(), nextModelName, model.getId())) {
            throw ExceptionEnum.MODEL_CONFIG_DUPLICATE.toException();
        }

        if (!nextModelName.equals(model.getModelName())) {
            model.setModelName(nextModelName);
            applyInferredCapabilities(
                    model,
                    providerType,
                    nextModelName,
                    JsonUtils.parseMap(model.getExtraSettings())
            );
        }

        AiModelConfig saved = modelRepository.save(model);
        return ModelRespVO.from(saved, provider);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteModel(Integer modelId) {
        Long userId = UserContext.requireCurrentUserId();
        AiModelConfig model = getOwnedModel(userId, modelId);
        AiModelProvider provider = getOwnedProvider(userId, model.getProviderId());
        if (Boolean.TRUE.equals(ProviderType.fromValue(provider.getProviderType()).getBuiltin())) {
            throw ExceptionEnum.MODEL_BUILTIN_PROVIDER_IMMUTABLE
                    .toFormattedException("默认供应商的模型由系统自动同步，不支持手动删除");
        }
        modelRepository.delete(model);
    }

    @Transactional(rollbackFor = Exception.class)
    public ModelTestRespVO testModel(Integer modelId) {
        Long userId = UserContext.requireCurrentUserId();
        AiModelConfig model = getOwnedModel(userId, modelId);
        AiModelProvider provider = getOwnedProvider(userId, model.getProviderId());
        ProviderType providerType = ProviderType.fromValue(provider.getProviderType());

        applyInferredCapabilities(
                model,
                providerType,
                model.getModelName(),
                JsonUtils.parseMap(model.getExtraSettings())
        );

        validateResolvedAddress(provider.getBaseUrl(), providerType);
        String apiKey = decryptApiKey(provider);

        OkHttpClient client = okHttpClient.newBuilder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(DEFAULT_REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(DEFAULT_REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build();

        boolean useResponses = ApiMode.RESPONSES.name().equalsIgnoreCase(model.getApiMode());
        String endpoint = UrlUtils.stripTrailingSlash(provider.getBaseUrl()) + (useResponses ? "/responses" : "/chat/completions");

        Map<String, Object> requestPayload = new LinkedHashMap<>();
        requestPayload.put("model", model.getModelName());
        if (useResponses) {
            requestPayload.put("input", "只回复 OK");
            requestPayload.put("max_output_tokens", 16);
        } else {
            requestPayload.put("messages", List.of(Map.of("role", "user", "content", "只回复 OK")));
            requestPayload.put("max_tokens", 16);
        }

        long startedNanos = System.nanoTime();
        ModelTestRespVO result;
        try {
            String jsonBody = objectMapper.writeValueAsString(requestPayload);
            Request request = new Request.Builder()
                    .url(endpoint)
                    .header("Authorization", "Bearer " + (StringUtils.isBlank(apiKey) ? "not-required" : apiKey))
                    .header("Accept", "application/json")
                    .post(RequestBody.create(jsonBody, MediaType.parse("application/json; charset=utf-8")))
                    .build();

            try (Response response = client.newCall(request).execute()) {
                String bodyText = readBodyText(response.body());
                long latencyMs = Math.round((System.nanoTime() - startedNanos) / 1_000_000.0);
                if (response.isSuccessful()) {
                    model.setLastTestStatus("SUCCESS");
                    model.setLastTestMessage("连接成功");
                    result = ModelTestRespVO.builder()
                            .success(true)
                            .message("连接成功")
                            .latencyMs(latencyMs)
                            .build();
                } else {
                    String errMsg = extractRemoteError(response.code(), bodyText);
                    model.setLastTestStatus("FAILED");
                    model.setLastTestMessage(errMsg);
                    result = ModelTestRespVO.builder()
                            .success(false)
                            .message(errMsg)
                            .latencyMs(latencyMs)
                            .build();
                }
            }
        } catch (Exception e) {
            long latencyMs = Math.round((System.nanoTime() - startedNanos) / 1_000_000.0);
            String errMsg = safeErrorMessage(e);
            model.setLastTestStatus("FAILED");
            model.setLastTestMessage(errMsg);
            result = ModelTestRespVO.builder()
                    .success(false)
                    .message(errMsg)
                    .latencyMs(latencyMs)
                    .build();
        }

        model.setLastTestAt(LocalDateTime.now());
        modelRepository.save(model);
        return result;
    }

    public RuntimeModelRespVO getRuntimeModel(Integer modelId, String internalKeyHeader) {
        verifyInternalKey(internalKeyHeader);
        Long userId = UserContext.requireCurrentUserId();
        if (modelId == null) {
            throw ExceptionEnum.MODEL_CONFIG_NOT_FOUND.toException();
        }
        AiModelConfig model = modelRepository.findByIdAndUserId(modelId, userId)
                .orElseThrow(ExceptionEnum.MODEL_CONFIG_NOT_FOUND::toException);
        AiModelProvider provider = getOwnedProvider(userId, model.getProviderId());
        ProviderType providerType = ProviderType.fromValue(provider.getProviderType());
        validateResolvedAddress(provider.getBaseUrl(), providerType);

        return RuntimeModelRespVO.builder()
                .id(model.getId())
                .providerId(provider.getId())
                .providerType(provider.getProviderType())
                .baseUrl(provider.getBaseUrl())
                .apiKeyEncrypted(provider.getApiKeyEncrypted())
                .modelName(model.getModelName())
                .apiMode(model.getApiMode())
                .supportsToolCalling(model.getSupportsToolCalling())
                .supportsStructuredOutput(model.getSupportsStructuredOutput())
                .supportsStreaming(model.getSupportsStreaming())
                .supportsReasoning(model.getSupportsReasoning())
                .build();
    }

    private void verifyInternalKey(String providedKey) {
        if (StringUtils.isBlank(credentialAesKey)) {
            throw ExceptionEnum.MODEL_CREDENTIAL_KEY_INVALID
                    .toFormattedException("未配置 MODEL_CREDENTIAL_MASTER_KEY");
        }
        if (StringUtils.isBlank(providedKey)) {
            throw ExceptionEnum.MODEL_INTERNAL_ACCESS_DENIED.toException();
        }
        String expected = DigestUtils.sha256(
                (INTERNAL_KEY_NAMESPACE + credentialAesKey).getBytes(StandardCharsets.UTF_8)
        );
        boolean matched = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedKey.trim().getBytes(StandardCharsets.UTF_8)
        );
        if (!matched) {
            throw ExceptionEnum.MODEL_INTERNAL_ACCESS_DENIED.toException();
        }
    }

    private AiModelProvider getOwnedProvider(Long userId, Integer providerId) {
        return providerRepository.findByIdAndUserId(providerId, userId)
                .orElseThrow(ExceptionEnum.MODEL_PROVIDER_NOT_FOUND::toException);
    }

    private AiModelConfig getOwnedModel(Long userId, Integer modelId) {
        return modelRepository.findByIdAndUserId(modelId, userId)
                .orElseThrow(ExceptionEnum.MODEL_CONFIG_NOT_FOUND::toException);
    }

    private String decryptApiKey(AiModelProvider provider) {
        if (StringUtils.isBlank(provider.getApiKeyEncrypted())) {
            return null;
        }
        try {
            return AesUtils.decrypt(provider.getApiKeyEncrypted(), credentialAesKey);
        } catch (RuntimeException e) {
            throw ExceptionEnum.MODEL_CREDENTIAL_KEY_INVALID.toFormattedException(e.getMessage());
        }
    }

    private void applyInferredCapabilities(
            AiModelConfig model,
            ProviderType providerType,
            String modelName,
            Map<String, Object> baseExtra
    ) {
        String normalizedName = modelName.trim().toLowerCase(Locale.ROOT);
        boolean isTextModel = NON_TEXT_MODEL_MARKERS.stream().noneMatch(normalizedName::contains);
        boolean isKnownProvider = providerType != ProviderType.OPENAI_COMPATIBLE;
        boolean supportsReasoning = isTextModel && (
                REASONING_MODEL_MARKERS.stream().anyMatch(normalizedName::contains)
                        || normalizedName.startsWith("o1")
                        || normalizedName.startsWith("o3")
                        || normalizedName.startsWith("o4")
                        || normalizedName.startsWith("gpt-5")
                        || normalizedName.startsWith("qwen3")
                        || normalizedName.contains("gemini-2.5")
        );

        model.setSupportsToolCalling(isTextModel && isKnownProvider);
        model.setSupportsStructuredOutput(
                isTextModel && (providerType == ProviderType.OPENAI || providerType == ProviderType.GEMINI)
        );
        model.setSupportsStreaming(isTextModel && isKnownProvider);
        model.setSupportsReasoning(supportsReasoning);

        Map<String, Object> extra = baseExtra == null ? new LinkedHashMap<>() : new LinkedHashMap<>(baseExtra);
        extra.put("capabilities_source", "INFERRED");
        model.setExtraSettings(JsonUtils.toJson(extra));
    }

    void validateResolvedAddress(String baseUrl, ProviderType providerType) {
        if (StringUtils.isBlank(baseUrl)) {
            throw ExceptionEnum.MODEL_BASE_URL_INVALID.toFormattedException("API地址不能为空");
        }
        if (providerType != null && providerType.getDefaultBaseUrl() != null) {
            if (UrlUtils.stripTrailingSlash(baseUrl).equalsIgnoreCase(UrlUtils.stripTrailingSlash(providerType.getDefaultBaseUrl()))) {
                return;
            }
        }
        URI uri;
        try {
            uri = new URI(baseUrl.trim());
        } catch (URISyntaxException e) {
            throw ExceptionEnum.MODEL_BASE_URL_INVALID.toFormattedException("API地址格式无效");
        }
        String host = uri.getHost();
        if (StringUtils.isBlank(host)) {
            throw ExceptionEnum.MODEL_BASE_URL_INVALID.toFormattedException("API地址格式无效");
        }
    }

    private static String readBodyText(ResponseBody body) throws IOException {
        return body == null ? "" : body.string();
    }

    private String extractRemoteError(int statusCode, String bodyText) {
        if (StringUtils.isNotBlank(bodyText)) {
            try {
                JsonNode node = objectMapper.readTree(bodyText);
                JsonNode errNode = node.path("error");
                if (errNode.isObject() && errNode.hasNonNull("message")) {
                    return truncateMessage("HTTP " + statusCode + ": " + errNode.get("message").asText());
                }
                if (errNode.isTextual()) {
                    return truncateMessage("HTTP " + statusCode + ": " + errNode.asText());
                }
                if (node.hasNonNull("message")) {
                    return truncateMessage("HTTP " + statusCode + ": " + node.get("message").asText());
                }
            } catch (Exception ignored) {
                // ignore non-json error body
            }
        }
        return "HTTP " + statusCode + " 请求失败";
    }

    private static String safeErrorMessage(Exception exc) {
        String message = exc.getMessage();
        if (StringUtils.isBlank(message)) {
            message = exc.getClass().getSimpleName();
        }
        return truncateMessage(message);
    }

    private static String truncateMessage(String raw) {
        String singleLine = raw.replace("\n", " ").replace("\r", " ").trim();
        return singleLine.length() > 500 ? singleLine.substring(0, 500) : singleLine;
    }

}
