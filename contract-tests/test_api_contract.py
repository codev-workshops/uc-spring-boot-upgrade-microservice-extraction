"""OpenAPI contract tests powered by Schemathesis.

Run against a live RealWorld backend (default: http://localhost:8080):
    contract-tests/.venv/bin/pytest contract-tests/test_api_contract.py -v
"""

from __future__ import annotations

import os
import uuid

import pytest
import requests
import schemathesis
from hypothesis import HealthCheck, assume, settings
from schemathesis.checks import (
    content_type_conformance,
    not_a_server_error,
    response_schema_conformance,
    status_code_conformance,
)

BASE_URL = os.environ.get("API_BASE_URL", "http://localhost:8080").rstrip("/")
OPENAPI_URL = os.environ.get("OPENAPI_URL", f"{BASE_URL}/v3/api-docs")

schema = schemathesis.openapi.from_url(
    OPENAPI_URL,
    config=schemathesis.Config.from_dict(
        {
            "generation": {"mode": "positive"},
            "phases": {"coverage": {"enabled": False}},
        }
    ),
)

CONTRACT_CHECKS = [
    not_a_server_error,
    status_code_conformance,
    content_type_conformance,
    response_schema_conformance,
]


def _register_test_user() -> dict:
    """Create an isolated user for contract testing so seeded accounts stay intact."""
    suffix = uuid.uuid4().hex[:8]
    payload = {
        "user": {
            "username": f"contract_{suffix}",
            "email": f"contract_{suffix}@example.com",
            "password": "Password123!",
        }
    }
    resp = requests.post(f"{BASE_URL}/users", json=payload, timeout=10)
    assert resp.status_code == 201, f"Failed to register test user: {resp.status_code} {resp.text}"
    user = resp.json()["user"]
    user["password"] = "Password123!"
    return user


@pytest.fixture(scope="session")
def auth_user() -> dict:
    return _register_test_user()


@pytest.fixture(scope="session")
def auth_headers(auth_user: dict) -> dict[str, str]:
    return {"Authorization": f"Bearer {auth_user['token']}"}


@schema.parametrize()
@settings(
    max_examples=10,
    deadline=None,
    suppress_health_check=[HealthCheck.too_slow, HealthCheck.filter_too_much],
)
def test_openapi_fuzz_contract(case: schemathesis.Case, auth_headers: dict[str, str]) -> None:
    """Fuzz every OpenAPI operation and validate status codes, content types, and schemas."""
    # Avoid mutating the test user's own email/password or deleting seeded articles during fuzzing
    if case.operation.path == "/user" and case.operation.method.upper() == "PUT":
        pytest.skip("Covered by dedicated stateful contract test to preserve session user")

    # Tomcat 9 / Spring StrictHttpFirewall reject encoded \, /, %, ;, and control chars in URL paths
    formatted_path = case.formatted_path.upper()
    assume(
        not any(
            token in formatted_path
            for token in ("%5C", "%2F", "%25", "%3B", "%00", "%0A", "%0D", "//", "..")
        )
    )
    for value in (case.path_parameters or {}).values():
        if isinstance(value, str):
            assume(
                value.strip() != ""
                and not any(ch in value for ch in ("\\", "/", "%", ";", "\r", "\n", "\x00"))
            )

    headers = dict(auth_headers) if case.operation.path not in ("/users", "/users/login") else {}
    response = case.call(headers=headers, timeout=10)
    case.validate_response(response, checks=CONTRACT_CHECKS)


@pytest.mark.parametrize(
    ("method", "path"),
    [
        ("GET", "/user"),
        ("PUT", "/user"),
        ("GET", "/articles/feed"),
        ("POST", "/articles"),
        ("POST", "/articles/nonexistent-slug/favorite"),
        ("DELETE", "/articles/nonexistent-slug/favorite"),
        ("POST", "/articles/nonexistent-slug/comments"),
        ("POST", "/profiles/johndoe/follow"),
        ("DELETE", "/profiles/johndoe/follow"),
    ],
)
def test_protected_endpoints_require_auth(method: str, path: str) -> None:
    """Every authenticated operation must return 401 when called without a JWT."""
    resp = requests.request(method, f"{BASE_URL}{path}", timeout=10)
    assert resp.status_code == 401, f"{method} {path} returned {resp.status_code}, expected 401"


def test_public_reads_conform_to_openapi_schema() -> None:
    """Public read endpoints return 200 without auth and satisfy their OpenAPI schemas."""
    # GET /tags
    tags_op = schema["/tags"]["GET"]
    tags_case = tags_op.Case()
    tags_resp = tags_case.call(timeout=10)
    assert tags_resp.status_code == 200
    tags_case.validate_response(tags_resp, checks=CONTRACT_CHECKS)

    # GET /articles
    articles_op = schema["/articles"]["GET"]
    articles_case = articles_op.Case()
    articles_resp = articles_case.call(timeout=10)
    assert articles_resp.status_code == 200
    articles_case.validate_response(articles_resp, checks=CONTRACT_CHECKS)

    articles = articles_resp.json().get("articles", [])
    if articles:
        slug = articles[0]["slug"]
        author = articles[0]["author"]["username"]

        # GET /articles/{slug}
        article_op = schema["/articles/{slug}"]["GET"]
        article_case = article_op.Case(path_parameters={"slug": slug})
        article_resp = article_case.call(timeout=10)
        assert article_resp.status_code == 200
        article_case.validate_response(article_resp, checks=CONTRACT_CHECKS)

        # GET /articles/{slug}/comments
        comments_op = schema["/articles/{slug}/comments"]["GET"]
        comments_case = comments_op.Case(path_parameters={"slug": slug})
        comments_resp = comments_case.call(timeout=10)
        assert comments_resp.status_code == 200
        comments_case.validate_response(comments_resp, checks=CONTRACT_CHECKS)

        # GET /profiles/{username}
        profile_op = schema["/profiles/{username}"]["GET"]
        profile_case = profile_op.Case(path_parameters={"username": author})
        profile_resp = profile_case.call(timeout=10)
        assert profile_resp.status_code == 200
        profile_case.validate_response(profile_resp, checks=CONTRACT_CHECKS)


def test_stateful_crud_lifecycle_conforms_to_openapi_schema(
    auth_user: dict, auth_headers: dict[str, str]
) -> None:
    """Validate full authenticated CRUD lifecycle against OpenAPI response schemas."""
    # POST /users/login
    login_op = schema["/users/login"]["POST"]
    login_case = login_op.Case(
        body={"user": {"email": auth_user["email"], "password": auth_user["password"]}}
    )
    login_resp = login_case.call(timeout=10)
    assert login_resp.status_code == 200
    login_case.validate_response(login_resp, checks=CONTRACT_CHECKS)

    # GET /user
    me_op = schema["/user"]["GET"]
    me_case = me_op.Case()
    me_resp = me_case.call(headers=auth_headers, timeout=10)
    assert me_resp.status_code == 200
    me_case.validate_response(me_resp, checks=CONTRACT_CHECKS)

    # PUT /user
    update_user_op = schema["/user"]["PUT"]
    update_user_case = update_user_op.Case(body={"user": {"bio": "Contract test bio"}})
    update_user_resp = update_user_case.call(headers=auth_headers, timeout=10)
    assert update_user_resp.status_code == 200
    update_user_case.validate_response(update_user_resp, checks=CONTRACT_CHECKS)

    # GET /articles/feed
    feed_op = schema["/articles/feed"]["GET"]
    feed_case = feed_op.Case()
    feed_resp = feed_case.call(headers=auth_headers, timeout=10)
    assert feed_resp.status_code == 200
    feed_case.validate_response(feed_resp, checks=CONTRACT_CHECKS)

    # POST /articles
    unique_title = f"Contract Test Article {uuid.uuid4().hex[:8]}"
    create_op = schema["/articles"]["POST"]
    create_case = create_op.Case(
        body={
            "article": {
                "title": unique_title,
                "description": "Contract test description",
                "body": "Contract test body",
                "tagList": ["contract-test"],
            }
        }
    )
    create_resp = create_case.call(headers=auth_headers, timeout=10)
    assert create_resp.status_code == 200
    create_case.validate_response(create_resp, checks=CONTRACT_CHECKS)
    slug = create_resp.json()["article"]["slug"]

    # PUT /articles/{slug}
    update_op = schema["/articles/{slug}"]["PUT"]
    update_case = update_op.Case(
        path_parameters={"slug": slug},
        body={"article": {"description": "Updated contract description"}},
    )
    update_resp = update_case.call(headers=auth_headers, timeout=10)
    assert update_resp.status_code == 200
    update_case.validate_response(update_resp, checks=CONTRACT_CHECKS)

    # POST /articles/{slug}/favorite
    fav_op = schema["/articles/{slug}/favorite"]["POST"]
    fav_case = fav_op.Case(path_parameters={"slug": slug})
    fav_resp = fav_case.call(headers=auth_headers, timeout=10)
    assert fav_resp.status_code == 200
    fav_case.validate_response(fav_resp, checks=CONTRACT_CHECKS)

    # DELETE /articles/{slug}/favorite
    unfav_op = schema["/articles/{slug}/favorite"]["DELETE"]
    unfav_case = unfav_op.Case(path_parameters={"slug": slug})
    unfav_resp = unfav_case.call(headers=auth_headers, timeout=10)
    assert unfav_resp.status_code == 200
    unfav_case.validate_response(unfav_resp, checks=CONTRACT_CHECKS)

    # POST /articles/{slug}/comments
    add_comment_op = schema["/articles/{slug}/comments"]["POST"]
    add_comment_case = add_comment_op.Case(
        path_parameters={"slug": slug},
        body={"comment": {"body": "Contract test comment"}},
    )
    add_comment_resp = add_comment_case.call(headers=auth_headers, timeout=10)
    assert add_comment_resp.status_code == 201
    add_comment_case.validate_response(add_comment_resp, checks=CONTRACT_CHECKS)
    comment_id = add_comment_resp.json()["comment"]["id"]

    # DELETE /articles/{slug}/comments/{id}
    del_comment_op = schema["/articles/{slug}/comments/{id}"]["DELETE"]
    del_comment_case = del_comment_op.Case(
        path_parameters={"slug": slug, "id": comment_id}
    )
    del_comment_resp = del_comment_case.call(headers=auth_headers, timeout=10)
    assert del_comment_resp.status_code == 204
    del_comment_case.validate_response(del_comment_resp, checks=CONTRACT_CHECKS)

    # DELETE /articles/{slug}
    del_article_op = schema["/articles/{slug}"]["DELETE"]
    del_article_case = del_article_op.Case(path_parameters={"slug": slug})
    del_article_resp = del_article_case.call(headers=auth_headers, timeout=10)
    assert del_article_resp.status_code == 204
    del_article_case.validate_response(del_article_resp, checks=CONTRACT_CHECKS)
