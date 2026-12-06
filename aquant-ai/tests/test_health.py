from fastapi.testclient import TestClient

from aquant_ai.main import app


def test_health() -> None:
    with TestClient(app) as client:
        response = client.get("/api/health")

    assert response.status_code == 200
    assert response.json() == {
        "status": "ok",
        "service": "AQuant AI",
        "environment": "development",
        "version": "0.1.0",
    }


def test_model_config_routes_are_no_longer_exposed_on_ai_service() -> None:
    paths = {route.path for route in app.routes if hasattr(route, "path")}
    assert not any(path.startswith("/api/modelConfig") for path in paths)
