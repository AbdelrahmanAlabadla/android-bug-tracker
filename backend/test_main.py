import os
import sqlite3
import pytest
from fastapi.testclient import TestClient

import main
main.DB_FILE = "test_bugs.db"

@pytest.fixture(autouse=True)
def setup_test_db():
    if os.path.exists("test_bugs.db"):
        os.remove("test_bugs.db")
    main.init_db()
    yield
    if os.path.exists("test_bugs.db"):
        os.remove("test_bugs.db")

client = TestClient(main.app)

def test_create_and_get_bug():
    payload = {
        "title": "Backend Test Bug",
        "description": "Testing FastAPI endpoint",
        "priority": "HIGH",
        "status": "OPEN"
    }
    response = client.post("/api/bugs", json=payload)
    assert response.status_code == 201
    data = response.json()
    assert data["title"] == "Backend Test Bug"
    assert "id" in data

    bug_id = data["id"]
    get_res = client.get(f"/api/bugs/{bug_id}")
    assert get_res.status_code == 200
    assert get_res.json()["title"] == "Backend Test Bug"

def test_prevent_duplicate_bug_id():
    payload = {
        "id": "fixed-id-123",
        "title": "Initial Bug",
        "description": "Desc",
        "priority": "LOW",
        "status": "OPEN"
    }
    res1 = client.post("/api/bugs", json=payload)
    assert res1.status_code == 201

    res2 = client.post("/api/bugs", json=payload)
    assert res2.status_code == 400
    assert "already exists" in res2.json()["detail"]

def test_update_and_delete_bug():
    payload = {
        "title": "Old Title",
        "description": "Old Desc",
        "priority": "LOW",
        "status": "OPEN"
    }
    res = client.post("/api/bugs", json=payload)
    bug_id = res.json()["id"]

    update_payload = {
        "title": "Updated Title",
        "description": "Updated Desc",
        "priority": "HIGH",
        "status": "RESOLVED"
    }
    put_res = client.put(f"/api/bugs/{bug_id}", json=update_payload)
    assert put_res.status_code == 200
    assert put_res.json()["title"] == "Updated Title"

    del_res = client.delete(f"/api/bugs/{bug_id}")
    assert del_res.status_code == 200

    get_res = client.get(f"/api/bugs/{bug_id}")
    assert get_res.status_code == 404

def test_bidirectional_sync():
    sync_payload = {
        "client_bugs": [
            {
                "id": "offline-client-bug-1",
                "title": "Offline Created Bug",
                "description": "Created while device had no internet",
                "priority": "HIGH",
                "status": "OPEN",
                "created_at": 1000,
                "updated_at": 1000,
                "sync_state": "PENDING_INSERT",
                "is_deleted": False
            }
        ],
        "last_sync_timestamp": 0
    }

    res = client.post("/api/bugs/sync", json=sync_payload)
    assert res.status_code == 200
    data = res.json()
    assert "offline-client-bug-1" in data["synced_ids"]
    assert len(data["server_bugs"]) == 1
    assert data["server_bugs"][0]["id"] == "offline-client-bug-1"
