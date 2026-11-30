import sqlite3
import time
from typing import List, Optional
from fastapi import FastAPI, HTTPException, status
from pydantic import BaseModel

app = FastAPI(title="Bug Tracker Backend API", version="1.0.0")

DB_FILE = "bugs.db"

def get_db_connection():
    conn = sqlite3.connect(DB_FILE)
    conn.row_factory = sqlite3.Row
    return conn

def init_db():
    conn = get_db_connection()
    cursor = conn.cursor()
    cursor.execute("""
        CREATE TABLE IF NOT EXISTS bugs (
            id TEXT PRIMARY KEY,
            title TEXT NOT NULL,
            description TEXT NOT NULL,
            priority TEXT NOT NULL,
            status TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            is_deleted INTEGER DEFAULT 0
        )
    """)
    conn.commit()
    conn.close()

init_db()

class BugCreate(BaseModel):
    id: Optional[str] = None
    title: str
    description: str
    priority: str
    status: str
    created_at: Optional[int] = None
    updated_at: Optional[int] = None

class BugResponse(BaseModel):
    id: str
    title: str
    description: str
    priority: str
    status: str
    created_at: int
    updated_at: int
    is_deleted: bool = False

class BugSyncItem(BaseModel):
    id: str
    title: str
    description: str
    priority: str
    status: str
    created_at: int
    updated_at: int
    sync_state: str = "SYNCED"
    is_deleted: bool = False

class SyncRequest(BaseModel):
    client_bugs: List[BugSyncItem]
    last_sync_timestamp: int = 0

class SyncResponse(BaseModel):
    server_bugs: List[BugResponse]
    synced_ids: List[str]
    server_time: int

@app.get("/api/bugs", response_model=List[BugResponse])
def get_all_bugs(updated_after: int = 0):
    conn = get_db_connection()
    cursor = conn.cursor()
    cursor.execute(
        "SELECT * FROM bugs WHERE is_deleted = 0 AND updated_at >= ? ORDER BY updated_at DESC",
        (updated_after,)
    )
    rows = cursor.fetchall()
    conn.close()
    return [
        BugResponse(
            id=row["id"],
            title=row["title"],
            description=row["description"],
            priority=row["priority"],
            status=row["status"],
            created_at=row["created_at"],
            updated_at=row["updated_at"],
            is_deleted=bool(row["is_deleted"])
        )
        for row in rows
    ]

@app.get("/api/bugs/{bug_id}", response_model=BugResponse)
def get_bug(bug_id: str):
    conn = get_db_connection()
    cursor = conn.cursor()
    cursor.execute("SELECT * FROM bugs WHERE id = ? AND is_deleted = 0", (bug_id,))
    row = cursor.fetchone()
    conn.close()
    if not row:
        raise HTTPException(status_code=404, detail="Bug report not found")
    return BugResponse(
        id=row["id"],
        title=row["title"],
        description=row["description"],
        priority=row["priority"],
        status=row["status"],
        created_at=row["created_at"],
        updated_at=row["updated_at"],
        is_deleted=bool(row["is_deleted"])
    )

@app.post("/api/bugs", response_model=BugResponse, status_code=status.HTTP_201_CREATED)
def create_bug(bug: BugCreate):
    import uuid
    bug_id = bug.id or str(uuid.uuid4())
    now = int(time.time() * 1000)
    created_at = bug.created_at or now
    updated_at = bug.updated_at or now

    conn = get_db_connection()
    cursor = conn.cursor()
    cursor.execute("SELECT id FROM bugs WHERE id = ?", (bug_id,))
    if cursor.fetchone():
        conn.close()
        raise HTTPException(status_code=400, detail="Bug with this ID already exists")

    cursor.execute("""
        INSERT INTO bugs (id, title, description, priority, status, created_at, updated_at, is_deleted)
        VALUES (?, ?, ?, ?, ?, ?, ?, 0)
    """, (bug_id, bug.title, bug.description, bug.priority, bug.status, created_at, updated_at))
    conn.commit()
    conn.close()

    return BugResponse(
        id=bug_id,
        title=bug.title,
        description=bug.description,
        priority=bug.priority,
        status=bug.status,
        created_at=created_at,
        updated_at=updated_at,
        is_deleted=False
    )

@app.put("/api/bugs/{bug_id}", response_model=BugResponse)
def update_bug(bug_id: str, bug: BugCreate):
    now = int(time.time() * 1000)
    conn = get_db_connection()
    cursor = conn.cursor()
    cursor.execute("SELECT * FROM bugs WHERE id = ?", (bug_id,))
    existing = cursor.fetchone()
    if not existing:
        conn.close()
        raise HTTPException(status_code=404, detail="Bug not found")

    updated_at = bug.updated_at or now
    created_at = existing["created_at"]

    cursor.execute("""
        UPDATE bugs
        SET title = ?, description = ?, priority = ?, status = ?, updated_at = ?, is_deleted = 0
        WHERE id = ?
    """, (bug.title, bug.description, bug.priority, bug.status, updated_at, bug_id))
    conn.commit()
    conn.close()

    return BugResponse(
        id=bug_id,
        title=bug.title,
        description=bug.description,
        priority=bug.priority,
        status=bug.status,
        created_at=created_at,
        updated_at=updated_at,
        is_deleted=False
    )

@app.delete("/api/bugs/{bug_id}", status_code=status.HTTP_200_OK)
def delete_bug(bug_id: str):
    now = int(time.time() * 1000)
    conn = get_db_connection()
    cursor = conn.cursor()
    cursor.execute("SELECT * FROM bugs WHERE id = ?", (bug_id,))
    existing = cursor.fetchone()
    if not existing:
        conn.close()
        raise HTTPException(status_code=404, detail="Bug not found")

    cursor.execute("UPDATE bugs SET is_deleted = 1, updated_at = ? WHERE id = ?", (now, bug_id))
    conn.commit()
    conn.close()
    return {"message": "Bug deleted successfully", "id": bug_id}

@app.post("/api/bugs/sync", response_model=SyncResponse)
def sync_bugs(sync_req: SyncRequest):
    now = int(time.time() * 1000)
    conn = get_db_connection()
    cursor = conn.cursor()

    synced_ids = []

    for item in sync_req.client_bugs:
        cursor.execute("SELECT * FROM bugs WHERE id = ?", (item.id,))
        existing = cursor.fetchone()

        if item.is_deleted or item.sync_state == "PENDING_DELETE":
            cursor.execute("UPDATE bugs SET is_deleted = 1, updated_at = ? WHERE id = ?", (item.updated_at, item.id))
            synced_ids.append(item.id)
        elif existing:
            if item.updated_at >= existing["updated_at"]:
                cursor.execute("""
                    UPDATE bugs
                    SET title = ?, description = ?, priority = ?, status = ?, updated_at = ?, is_deleted = 0
                    WHERE id = ?
                """, (item.title, item.description, item.priority, item.status, item.updated_at, item.id))
            synced_ids.append(item.id)
        else:
            cursor.execute("""
                INSERT INTO bugs (id, title, description, priority, status, created_at, updated_at, is_deleted)
                VALUES (?, ?, ?, ?, ?, ?, ?, 0)
            """, (item.id, item.title, item.description, item.priority, item.status, item.created_at, item.updated_at))
            synced_ids.append(item.id)

    conn.commit()

    cursor.execute("SELECT * FROM bugs WHERE is_deleted = 0")
    rows = cursor.fetchall()
    conn.close()

    server_bugs = [
        BugResponse(
            id=row["id"],
            title=row["title"],
            description=row["description"],
            priority=row["priority"],
            status=row["status"],
            created_at=row["created_at"],
            updated_at=row["updated_at"],
            is_deleted=bool(row["is_deleted"])
        )
        for row in rows
    ]

    return SyncResponse(
        server_bugs=server_bugs,
        synced_ids=synced_ids,
        server_time=now
    )

if __name__ == "__main__":
    import uvicorn
    uvicorn.run("main:app", host="0.0.0.0", port=8000, reload=True)
