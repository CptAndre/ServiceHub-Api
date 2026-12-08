#!/usr/bin/env python3
"""Validate ServiceHub API health, contracts and the service booking journey."""
import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import secrets
import sys
import urllib.error
import urllib.request
import uuid

STEP_NAMES = [
    "Conexão", "Cadastro do prestador", "Cadastro do cliente", "Login do prestador", "Login do cliente",
    "Publicação do serviço", "Contratação e preço histórico", "Aceite", "Início", "Conclusão",
    "Avaliação", "Consulta pública das avaliações", "Sem token: 401", "Cliente publicando: 403",
    "Reabertura proibida: 409",
]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", default="http://127.0.0.1:8090")
    parser.add_argument("--expected-version")
    parser.add_argument("--write", action="store_true", help="Run the 15 journey steps with fictitious accounts")
    parser.add_argument("--cors-origin", help="Also check the explicitly allowed browser origin")
    parser.add_argument("--report", type=Path, help="Save a JSON report without credentials or response bodies")
    args = parser.parse_args()
    base = args.base_url.rstrip("/")
    report = {"source": "ServiceHub API smoke test", "api_url": base, "success": False,
              "created_at": datetime.now(timezone.utc).isoformat(), "steps": [], "checks": []}

    def check(condition, message):
        if not condition:
            raise AssertionError(message)

    def call(method, path, body=None, token=None, expected=200, extra_headers=None, origin=None,
             expected_problem_type=None):
        request_id = "smoke-" + uuid.uuid4().hex
        headers = {"Accept": "application/json", "X-Request-Id": request_id}
        if token:
            headers["Authorization"] = "Bearer " + token
        if extra_headers:
            headers.update(extra_headers)
        data = None if body is None else json.dumps(body).encode("utf-8")
        if data is not None:
            headers["Content-Type"] = "application/json"
        request = urllib.request.Request(base + path, data=data, headers=headers, method=method)
        try:
            response = urllib.request.urlopen(request, timeout=15)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            code = response.code
            check(response.headers.get("X-Request-Id") == request_id, f"{method} {path}: missing request-id correlation")
            check(code == expected, f"{method} {path}: expected {expected}, received {code}")
            if origin:
                check(response.headers.get("Access-Control-Allow-Origin") == origin, "CORS origin was not explicitly allowed")
            content_type = response.headers.get("Content-Type", "")
            content = response.read()
        result = json.loads(content) if content and "json" in content_type else content.decode("utf-8") if content else None
        if code >= 400:
            check(content_type.split(";", 1)[0] == "application/problem+json", f"{path}: expected application/problem+json")
            check(isinstance(result, dict) and result.get("status") == code, f"{path}: inconsistent problem status")
            problem_type = expected_problem_type or f"urn:servicehub:problem:http-{code}"
            check(result.get("type") == problem_type, f"{path}: inconsistent problem type")
            check(result.get("title") and result.get("detail") and result.get("instance"), f"{path}: incomplete ProblemDetail")
        return result

    def step(number, action):
        item = {"step": number, "name": STEP_NAMES[number - 1]}
        try:
            result = action()
        except (AssertionError, KeyError, ValueError, OSError) as error:
            item.update(status="FAIL", reason=str(error))
            report["steps"].append(item)
            raise
        item["status"] = "PASS"
        report["steps"].append(item)
        print(f"{number:02d}/15 PASS - {item['name']}")
        return result

    try:
        check(call("GET", "/actuator/health")["status"] == "UP", "Application health is not UP")
        report["checks"].append("health UP")

        def connection():
            info = call("GET", "/api/v1/info")
            check(info["status"] == "OK", "Info status is not OK")
            if args.expected_version:
                check(info["versao"] == args.expected_version, "Artifact version differs from the expected version")
            report["artifact_version"] = info["versao"]
        step(1, connection)
        spec = call("GET", "/api-docs/v1")
        check(spec["paths"] and all(path.startswith("/api/v1/") for path in spec["paths"]), "Invalid OpenAPI v1 paths")
        check("providerId" not in spec["components"]["schemas"]["ServicoRequestDTO"]["properties"], "Ownership field exposed in service input")
        check("swagger-ui" in call("GET", "/docs"), "Swagger UI did not load")
        report["checks"].extend(["OpenAPI v1", "Swagger /docs", "request-id correlation"])
        if args.cors_origin:
            call("OPTIONS", "/api/v1/servicos", extra_headers={"Origin": args.cors_origin,
                 "Access-Control-Request-Method": "POST", "Access-Control-Request-Headers": "Authorization,X-Request-Id"}, origin=args.cors_origin)
            report["checks"].append("explicit CORS origin")
        if not args.write:
            report["success"] = True
            return

        def register(role):
            email = "smoke-" + uuid.uuid4().hex + "@example.invalid"
            password = secrets.token_urlsafe(24)
            user = call("POST", "/api/v1/auth/register", {"fullName": "Teste ServiceHub", "email": email,
                        "password": password, "role": role}, expected=201)
            check("password" not in user and "passwordHash" not in user, "Sensitive fields in registration response")
            return {"id": user["id"], "email": email, "password": password}

        provider = step(2, lambda: register("PROVIDER"))
        client = step(3, lambda: register("CLIENT"))

        def login(user):
            token = call("POST", "/api/v1/auth/login", {"email": user["email"], "password": user["password"]})["accessToken"]
            check(bool(token), "Missing accessToken")
            return token
        provider_token = step(4, lambda: login(provider))
        client_token = step(5, lambda: login(client))

        def publish():
            service = call("POST", "/api/v1/servicos", {"title": "Suporte", "price": 150, "category": "SUPORTE_TECNICO"}, provider_token, 201)
            check(service["providerId"] == provider["id"], "Provider does not match the authenticated account")
            return service
        service = step(6, publish)

        def book():
            booking = call("POST", "/api/v1/contratos/bookings", {"clientId": client["id"], "serviceId": service["id"]}, client_token, 201)
            check(booking["status"] == "PENDING" and booking["totalPrice"] == service["price"], "Invalid initial state or price snapshot")
            return booking
        booking = step(7, book)
        for number, state in ((8, "ACCEPTED"), (9, "IN_PROGRESS"), (10, "COMPLETED")):
            def transition(state=state):
                updated = call("PATCH", f"/api/v1/contratos/{booking['id']}", {"status": state}, provider_token)
                check(updated["status"] == state, "Order transition was not applied")
            step(number, transition)
        review = {"rating": 5, "comment": "Teste local", "requestId": booking["id"]}
        step(11, lambda: call("POST", "/api/v1/avaliacoes", review, client_token, 201))

        def public_reviews():
            page = call("GET", f"/api/v1/prestadores/{provider['id']}/avaliacoes")
            check(any(item["requestId"] == booking["id"] and item["rating"] == 5 for item in page["content"]), "Review not available publicly")
        step(12, public_reviews)
        step(13, lambda: call("GET", "/api/v1/prestadores", expected=401,
                              expected_problem_type="urn:servicehub:problem:unauthorized"))
        step(14, lambda: call("POST", "/api/v1/servicos", {"title": "Proibido", "price": 150, "category": "LIMPEZA"},
                              client_token, 403, expected_problem_type="urn:servicehub:problem:forbidden"))
        step(15, lambda: call("PATCH", f"/api/v1/contratos/{booking['id']}", {"status": "PENDING"},
                              provider_token, 409, expected_problem_type="urn:servicehub:problem:invalid-transition"))
        call("POST", "/api/v1/avaliacoes", review, client_token, 409)
        call("DELETE", f"/api/v1/servicos/{service['id']}", token=provider_token, expected=204)
        call("DELETE", f"/api/v1/prestadores/{provider['id']}", token=provider_token, expected=204)
        call("GET", "/api/v1/prestadores", token=provider_token, expected=401,
             expected_problem_type="urn:servicehub:problem:unauthorized")
        report["checks"].extend(["unique review", "soft deletion", "inactive user's token rejected"])
        report["success"] = True
        print("15 ServiceHub journey steps passed.")
    except (AssertionError, KeyError, ValueError, OSError) as error:
        report["error"] = str(error)
        raise
    finally:
        if args.write:
            completed = {item["step"] for item in report["steps"]}
            report["steps"].extend({"step": n, "name": name, "status": "SKIPPED"}
                                   for n, name in enumerate(STEP_NAMES, 1) if n not in completed)
        if args.report:
            args.report.parent.mkdir(parents=True, exist_ok=True)
            args.report.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    try:
        main()
    except (AssertionError, KeyError, ValueError, OSError) as error:
        print(f"ServiceHub smoke test failed: {error}", file=sys.stderr)
        sys.exit(1)
