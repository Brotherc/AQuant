package com.brotherc.aquant.modelconfig.service;

import com.brotherc.aquant.common.exception.BusinessException;
import com.brotherc.aquant.common.utils.DigestUtils;
import com.brotherc.aquant.common.utils.UserContext;
import com.brotherc.aquant.modelconfig.entity.AiModelProvider;
import com.brotherc.aquant.modelconfig.model.vo.ModelCreateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.ModelRespVO;
import com.brotherc.aquant.modelconfig.model.vo.ModelTestRespVO;
import com.brotherc.aquant.modelconfig.model.vo.ProviderCreateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.ProviderRespVO;
import com.brotherc.aquant.modelconfig.model.vo.ProviderUpdateReqVO;
import com.brotherc.aquant.modelconfig.model.vo.RuntimeModelRespVO;
import com.brotherc.aquant.modelconfig.repository.AiModelConfigRepository;
import com.brotherc.aquant.modelconfig.repository.AiModelProviderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
class ModelConfigServiceTest {

    private static final String TEST_MASTER_KEY = "AQuant@2026!ModelCredentialKey#1";

    @Autowired
    private AiModelProviderRepository providerRepository;

    @Autowired
    private AiModelConfigRepository modelRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicReference<MockHttpHandler> httpHandlerRef = new AtomicReference<>();
    private ModelConfigService service;

    @FunctionalInterface
    interface MockHttpHandler {
        Response handle(Request request) throws Exception;
    }

    @BeforeEach
    void setUp() {
        UserContext.set(7L, "tester");
        OkHttpClient mockClient = new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    MockHttpHandler handler = httpHandlerRef.get();
                    if (handler == null) {
                        throw new IllegalStateException("未设置 MockHttpHandler");
                    }
                    try {
                        return handler.handle(chain.request());
                    } catch (Exception e) {
                        if (e instanceof java.io.IOException ioException) {
                            throw ioException;
                        }
                        throw new java.io.IOException(e.getMessage(), e);
                    }
                })
                .build();
        service = new ModelConfigService(
                providerRepository,
                modelRepository,
                mockClient,
                objectMapper
        );
        ReflectionTestUtils.setField(service, "credentialAesKey", TEST_MASTER_KEY);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void builtinProvidersSyncModelsAutomaticallyAndRejectManualModelMutation() {
        List<ProviderRespVO> initial = service.listProviders(null);
        assertEquals(6, initial.size());
        ProviderRespVO deepseek = initial.get(1);

        ProviderUpdateReqVO configBuiltinKey = new ProviderUpdateReqVO();
        configBuiltinKey.setId(deepseek.getId());
        configBuiltinKey.setApiKey("sk-deepseek-secret-9876");
        service.updateProvider(configBuiltinKey);

        // 内置供应商禁止手动新增模型
        ModelCreateReqVO illegalManualModel = new ModelCreateReqVO();
        illegalManualModel.setProviderId(deepseek.getId());
        illegalManualModel.setModelName("deepseek-chat");
        assertThrows(BusinessException.class, () -> service.createModel(illegalManualModel));

        // 首次同步：自动过滤掉 embedding / whisper 非对话模型
        httpHandlerRef.set(request -> jsonResponse(
                request,
                200,
                "{\"data\":[{\"id\":\"deepseek-chat\"},{\"id\":\"deepseek-reasoner\"},{\"id\":\"text-embedding-3-small\"},{\"id\":\"whisper-1\"}]}"
        ));
        List<ModelRespVO> synced = service.syncProviderModels(deepseek.getId());
        assertEquals(2, synced.size());
        assertEquals(List.of("deepseek-chat", "deepseek-reasoner"), synced.stream().map(ModelRespVO::getModelName).toList());
        assertTrue(synced.get(1).getSupportsReasoning());

        // 内置供应商下的模型禁止手动删除
        ModelRespVO reasoner = synced.get(1);
        assertThrows(BusinessException.class, () -> service.deleteModel(reasoner.getId()));

        // 二次增量同步：保留仍在售模型，移除厂商已下线模型，插入新发布模型
        httpHandlerRef.set(request -> jsonResponse(
                request,
                200,
                "{\"data\":[{\"id\":\"deepseek-reasoner\"},{\"id\":\"deepseek-v4\"}]}"
        ));
        List<ModelRespVO> resynced = service.syncProviderModels(deepseek.getId());
        assertEquals(2, resynced.size());
        assertEquals("deepseek-reasoner", resynced.get(0).getModelName());
        assertEquals("deepseek-v4", resynced.get(1).getModelName());

        // 自定义兼容供应商仍支持手动增删模型与删除供应商
        ProviderCreateReqVO createCustom = new ProviderCreateReqVO();
        createCustom.setName("硅基流动");
        createCustom.setBaseUrl("https://api.siliconflow.cn/v1");
        createCustom.setApiKey("sk-sf-1122");
        ProviderRespVO custom = service.createProvider(createCustom);

        ModelCreateReqVO customModelReq = new ModelCreateReqVO();
        customModelReq.setProviderId(custom.getId());
        customModelReq.setModelName("Qwen/Qwen2.5-72B");
        ModelRespVO customModel = service.createModel(customModelReq);
        assertEquals("Qwen/Qwen2.5-72B", customModel.getModelName());

        // 自定义供应商同步模型采用增量补齐：新增远端模型且不误删用户手动添加的非默认模型
        httpHandlerRef.set(request -> jsonResponse(
                request,
                200,
                "{\"data\":[{\"id\":\"Pro/deepseek-ai/DeepSeek-V3\"}]}"
        ));
        List<ModelRespVO> customSynced = service.syncProviderModels(custom.getId());
        assertEquals(2, customSynced.size());
        assertEquals(
                List.of("Qwen/Qwen2.5-72B", "Pro/deepseek-ai/DeepSeek-V3"),
                customSynced.stream().map(ModelRespVO::getModelName).toList()
        );

        // 按 builtin 过滤供应商，按 providerId 过滤模型列表
        assertEquals(6, service.listProviders(true).size());
        assertEquals(1, service.listProviders(false).size());
        assertEquals(custom.getId(), service.listProviders(false).get(0).getId());
        assertEquals(2, service.listModels(deepseek.getId()).size());
        assertEquals(2, service.listModels(custom.getId()).size());

        service.deleteProvider(custom.getId());
        assertEquals(0, service.listProviders(false).size());
        assertEquals(6, service.listProviders(null).size());
    }

    @Test
    void listAvailableModelsRequiresApiKeyAndDecryptsV1Key() {
        ProviderRespVO openai = service.listProviders(null).get(0);
        assertThrows(BusinessException.class, () -> service.listAvailableModels(openai.getId()));

        ProviderUpdateReqVO setKey = new ProviderUpdateReqVO();
        setKey.setId(openai.getId());
        setKey.setApiKey("sk-openai-v1-key");
        service.updateProvider(setKey);

        AtomicReference<String> capturedAuth = new AtomicReference<>();
        httpHandlerRef.set(request -> {
            capturedAuth.set(request.header("Authorization"));
            assertEquals("https://api.openai.com/v1/models", request.url().toString());
            return jsonResponse(request, 200, "{\"data\":[{\"id\":\"gpt-5\"},{\"id\":\"GPT-4o\"},{\"id\":\"gpt-5\"}]}");
        });

        List<String> available = service.listAvailableModels(openai.getId());
        assertEquals("Bearer sk-openai-v1-key", capturedAuth.get());
        assertEquals(List.of("GPT-4o", "gpt-5"), available);

        AiModelProvider rawEntity = providerRepository.findById(openai.getId()).orElseThrow();
        rawEntity.setApiKeyEncrypted("legacy-without-version-prefix");
        providerRepository.saveAndFlush(rawEntity);
        assertThrows(BusinessException.class, () -> service.listAvailableModels(openai.getId()));
    }

    @Test
    void testModelSupportsResponsesAndRecordsFailureSafely() {
        ProviderRespVO openai = service.listProviders(null).get(0);
        ProviderUpdateReqVO setKey = new ProviderUpdateReqVO();
        setKey.setId(openai.getId());
        setKey.setApiKey("sk-openai-1234");
        service.updateProvider(setKey);

        httpHandlerRef.set(request -> jsonResponse(request, 200, "{\"data\":[{\"id\":\"gpt-5\"}]}"));
        ModelRespVO model = service.syncProviderModels(openai.getId()).get(0);
        assertEquals("RESPONSES", model.getApiMode());

        httpHandlerRef.set(request -> {
            assertEquals("https://api.openai.com/v1/responses", request.url().toString());
            Buffer buf = new Buffer();
            assertNotNull(request.body());
            request.body().writeTo(buf);
            String body = buf.readUtf8();
            assertTrue(body.contains("\"max_output_tokens\":16"));
            return jsonResponse(request, 200, "{\"id\":\"resp_1\"}");
        });

        ModelTestRespVO okResult = service.testModel(model.getId());
        assertTrue(okResult.getSuccess());
        assertEquals("SUCCESS", service.listModels(null).get(0).getLastTestStatus());

        httpHandlerRef.set(request -> jsonResponse(
                request,
                401,
                "{\"error\":{\"message\":\"Incorrect API key provided\"}}"
        ));

        ModelTestRespVO failResult = service.testModel(model.getId());
        assertFalse(failResult.getSuccess());
        assertTrue(failResult.getMessage().contains("Incorrect API key provided"));
        assertEquals("FAILED", service.listModels(null).get(0).getLastTestStatus());
    }

    @Test
    void ssrfValidationAndInternalRuntimeAuthAreEnforced() throws Exception {
        ProviderCreateReqVO badUrl = new ProviderCreateReqVO();
        badUrl.setName("内网探测");
        badUrl.setBaseUrl("https://127.0.0.1:8443/v1");
        badUrl.setApiKey("sk-test");
        assertThrows(BusinessException.class, () -> service.createProvider(badUrl));

        ProviderCreateReqVO customReq = new ProviderCreateReqVO();
        customReq.setName("自定义网关");
        customReq.setBaseUrl("https://llm.example.com/v1");
        customReq.setApiKey("sk-custom-0001");
        service.createProvider(customReq);

        ProviderRespVO deepseek = service.listProviders(null).get(1);
        ProviderUpdateReqVO keyReq = new ProviderUpdateReqVO();
        keyReq.setId(deepseek.getId());
        keyReq.setApiKey("sk-ds-9999");
        service.updateProvider(keyReq);

        httpHandlerRef.set(request -> jsonResponse(request, 200, "{\"data\":[{\"id\":\"deepseek-chat\"}]}"));
        ModelRespVO createdModel = service.syncProviderModels(deepseek.getId()).get(0);

        assertThrows(BusinessException.class, () -> service.getRuntimeModel(createdModel.getId(), null));
        assertThrows(BusinessException.class, () -> service.getRuntimeModel(createdModel.getId(), "wrong-key"));

        String validInternalKey = DigestUtils.sha256(
                ("aquant-internal-runtime:" + TEST_MASTER_KEY).getBytes(StandardCharsets.UTF_8)
        );
        assertThrows(BusinessException.class, () -> service.getRuntimeModel(null, validInternalKey));
        RuntimeModelRespVO runtime = service.getRuntimeModel(createdModel.getId(), validInternalKey);
        assertEquals(createdModel.getId(), runtime.getId());
        assertEquals("deepseek-chat", runtime.getModelName());
        assertNotNull(runtime.getApiKeyEncrypted());
    }

    private static Response jsonResponse(Request request, int code, String json) {
        return new Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(code == 200 ? "OK" : "Error")
                .body(ResponseBody.create(json, MediaType.parse("application/json")))
                .build();
    }
}
