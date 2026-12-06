# AQuant AI

AQuant 的独立 Python AI 服务脚手架，后续用于承载固定持仓会诊 Workflow、对话式问答和 Agent 工具编排。

## 技术栈

- Python 3.11+
- FastAPI
- Pydantic / Pydantic Settings
- OpenAI Agents SDK
- SQLAlchemy
- AES-GCM 模型密钥加密
- Pytest / Ruff

## 本地启动

### macOS / Linux

```bash
cd aquant-ai
python3.11 -m venv .venv
source .venv/bin/activate
pip install -e ".[dev]"
cp .env.example .env
uvicorn aquant_ai.main:app --reload --host 0.0.0.0 --port 8085
```

### Windows PowerShell

```powershell
cd aquant-ai
py -3.11 -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -e ".[dev]"
Copy-Item .env.example .env
uvicorn aquant_ai.main:app --reload --host 0.0.0.0 --port 8085
```

如果 PowerShell 禁止执行激活脚本，可以仅对当前窗口临时放开：

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\.venv\Scripts\Activate.ps1
```

使用完毕后，两个平台都可以执行 `deactivate` 退出虚拟环境。关闭当前终端窗口也会自动退出。

启动后可以访问：

- 健康检查：`http://localhost:8085/api/health`
- OpenAPI 文档：`http://localhost:8085/docs`

## 模型配置与运行凭据

模型供应商（`ai_model_provider`）与模型配置（`ai_model_config`）两张表已统一由 `aquant-backend`（`a-quant`）维护，`aquant-ai` 在运行时通过内部鉴权接口按需读取用户模型连接配置并在内存中解密 API Key。启动前至少需要在 `.env` 中配置：

```dotenv
# 与 aquant-backend 的 jwt.secret 保持一致，用于识别当前登录用户
AQUANT_JWT_SECRET=replace-with-backend-jwt-secret

# 与 aquant-backend 的 aquant.ai.credential-aes-key 保持一致（UTF-8 编码后恰好 32 字节）
MODEL_CREDENTIAL_MASTER_KEY=AQuant@2026!ModelCredentialKey#1

# 与 Java 服务连接同一个 MySQL 数据库（用于持久化会诊任务与角色结果）
DATABASE_URL=mysql+asyncmy://test:testtest@127.0.0.1:3306/nocobase?charset=utf8mb4
```

生产环境可以使用下面的命令生成由 32 个可打印字符组成的随机主密钥：

```bash
python -c "import secrets,string; chars=string.ascii_letters+string.digits; print(''.join(secrets.choice(chars) for _ in range(32)))"
```

主密钥需在 `aquant-backend` 与 `aquant-ai` 之间保持一致，一旦用于加密模型 API Key 就不能随意更换，否则已有密文将无法解密。

生产环境请通过环境变量替换真实账号和密码，例如：

```dotenv
DATABASE_URL=mysql+asyncmy://user:password@127.0.0.1:3306/nocobase?charset=utf8mb4
```

登录 AQuant 后，可从右上角用户头像菜单进入“模型配置”，直接通过 `aquant-backend`（`/api/modelConfig/*`）添加供应商、拉取可用模型、测试连通性并设置默认主模型，日常模型管理无需依赖 `aquant-ai` 启动。
前端访问持仓会诊等 AI 编排能力时，开发环境通过 `/ai-api` 代理访问 `http://localhost:8085/api`，生产环境由网关或 Nginx 将 `/ai-api/*` 转发到 `aquant-ai:8085/api/*`。

## 质量检查

```bash
pytest
ruff check .
```

## 目录说明

```text
src/aquant_ai/
├── agents/       # 跨业务 Agent 定义与编排
├── api/          # 公共 API 路由装配
├── clients/      # Java 后端及外部服务客户端
├── core/         # 配置和基础设施
├── health/       # 健康检查业务
├── model_config/ # 运行时模型连接契约与 OpenAI Agents SDK 运行配置工厂
├── portfolio_diagnosis/ # 持仓会诊的数据契约、任务状态机、持久化和接口
├── workflows/    # 固定 AI Workflow
└── main.py       # 应用入口
```
