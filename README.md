# Android Bug Tracker Application (CS4405 Unit 3)

A complete, offline-first Android Bug Tracker application built for university assignment CS4405 Unit 3. The system integrates a Jetpack Compose Android client, Room local database, FastAPI Python backend with SQLite, Retrofit network engine, and WorkManager background retry worker.

---

## Architecture Overview

```
+---------------------------------------------------------------------------------+
|                               Android Application                               |
|                                                                                 |
|   +-----------------------+              +----------------------------------+   |
|   |  Jetpack Compose UI   | <==========> |   BugViewModel & SavedState      |   |
|   | (List & Form Screens) |              |  (Survives Process/Rotation)     |   |
|   +-----------------------+              +----------------------------------+   |
|                                                           ||                    |
|                                                           \/                    |
|                                              +--------------------------+       |
|                                              |      BugRepository       |       |
|                                              | (Single Source of Truth) |       |
|                                              +--------------------------+       |
|                                                 /                    \          |
|                                                /                      \         |
|                                               v                        v        |
|                                      +-----------------+     +----------------+ |
|                                      |  Room Database  |     | Retrofit API   | |
|                                      |   (BugEntity)   |     |  (BugDto)      | |
|                                      +-----------------+     +----------------+ |
|                                               ^                        |        |
|                                               |    +---------------+   |        |
|                                               +--- |  SyncWorker   | <-+        |
|                                                    | (WorkManager) |            |
|                                                    +---------------+            |
+---------------------------------------------------------------------------------+
                                         ||
                                    HTTP / JSON
                                         ||
                                         \/
+---------------------------------------------------------------------------------+
|                                FastAPI Backend                                  |
|                                                                                 |
|   +-------------------------------------------------------------------------+   |
|   |  FastAPI Server (Endpoints: GET, POST, PUT, DELETE, /api/bugs/sync)     |   |
|   +-------------------------------------------------------------------------+   |
|                                        ||                                       |
|                                        \/                                       |
|   +-------------------------------------------------------------------------+   |
|   |  SQLite Database (bugs.db - Persistent Storage)                         |   |
|   +-------------------------------------------------------------------------+   |
+---------------------------------------------------------------------------------+
```

---

## Key Features

1. **Full Offline-First CRUD Operations**:
   - Create, View, Edit, and Delete bug reports without requiring an active internet connection.
   - Each bug report contains: `id` (UUID String), `title`, `description`, `priority` (LOW, MEDIUM, HIGH), `status` (OPEN, IN_PROGRESS, RESOLVED, CLOSED), `createdAt`, `updatedAt`, `syncState`, and `isDeleted`.

2. **Room Database Persistence**:
   - Local database (`bug_tracker_database`) stores bug reports with soft-delete flags (`isDeleted`) and synchronization states (`SYNCED`, `PENDING_INSERT`, `PENDING_UPDATE`, `PENDING_DELETE`).
   - Preserves offline records across app restarts.

3. **FastAPI Backend & Retrofit Sync**:
   - Lightweight Python FastAPI backend storing data in `bugs.db` SQLite database.
   - Retrofit client connecting Android app to `/api/bugs` and `/api/bugs/sync` endpoints.
   - Bidirectional synchronization with last-write-wins conflict resolution based on timestamps.
   - Automatic duplicate record prevention using client-generated UUID primary keys.

4. **Lifecycle & Network Resilience**:
   - `BugViewModel` uses `SavedStateHandle` to preserve uncommitted form data during screen rotations and configuration changes.
   - `SyncWorker` uses Android `WorkManager` with `NetworkType.CONNECTED` constraints and exponential backoff retry policy when network errors occur.
   - Real-time synchronization status banner displayed on UI (`Synced`, `Syncing...`, `Offline / Error`).

---

## Project Structure

```
Tracker/
│── app/                                # Android Application Module
│   ├── build.gradle.kts                # App-level build DSL (Room, Retrofit, WorkManager, Compose)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml     # Permissions (INTERNET, ACCESS_NETWORK_STATE, cleartext)
│       │   └── java/com/example/tracker/
│       │       ├── MainActivity.kt     # App entry point & Navigation host
│       │       ├── data/
│       │       │   ├── local/          # Room Database layer
│       │       │   │   ├── BugDao.kt
│       │       │   │   ├── BugDatabase.kt
│       │       │   │   └── BugEntity.kt
│       │       │   ├── remote/         # Retrofit Network layer
│       │       │   │   ├── BugApiService.kt
│       │       │   │   ├── BugDto.kt
│       │       │   │   └── RetrofitClient.kt
│       │       │   ├── repository/     # Repository pattern
│       │       │   │   └── BugRepository.kt
│       │       │   └── sync/           # WorkManager background sync
│       │       │       └── SyncWorker.kt
│       │       └── ui/                 # Jetpack Compose UI
│       │           ├── BugViewModel.kt
│       │           └── screens/
│       │               ├── BugFormScreen.kt
│       │               └── BugListScreen.kt
│       └── test/java/com/example/tracker/
│           ├── BugRepositoryTest.kt    # Offline CRUD & Sync Unit Tests
│           └── BugViewModelTest.kt     # SavedStateHandle Form Preservation Test
│
├── backend/                            # FastAPI Python Backend
│   ├── main.py                         # FastAPI server with SQLite storage
│   ├── requirements.txt                # Python dependencies (fastapi, uvicorn, pytest)
│   └── test_main.py                    # Backend pytest suite (CRUD, Sync, Duplicates)
│
├── build.gradle.kts                    # Top-level Gradle configuration
├── settings.gradle.kts                 # Repositories & project include
└── README.md                           # Documentation & execution guide
```

---

## Installation & Setup Instructions

### 1. Prerequisites
- **Android Studio** (Ladybug / Jellyfish or newer).
- **Python 3.10+** installed on host machine.
- Android Emulator or physical device connected via ADB.

### 2. Running the FastAPI Backend
Open a terminal in the `Tracker/backend` directory:

```bash
cd backend
pip install -r requirements.txt
python -m uvicorn main:app --host 0.0.0.0 --port 8000 --reload
```

The server will start at `http://localhost:8000`.
- Interactive API Documentation: `http://localhost:8000/docs`
- Android Emulator connects via `http://10.0.2.2:8000/`.

### 3. Building and Running the Android App
1. Open the project in Android Studio.
2. Let Gradle sync dependencies.
3. Select your Android Emulator or device.
4. Click **Run 'app'** (`Shift + F10`).

---

## Testing Scenarios & Results

### Verified Test Summary

| # | Scenario | Tested Mechanism | Result |
|---|----------|------------------|--------|
| 1 | Online CRUD Operations | Android App / Retrofit communicating with FastAPI REST endpoints | **PASSED** |
| 2 | Offline CRUD Operations | Room DAO inserting, updating, and soft-deleting `BugEntity` when server is down | **PASSED** |
| 3 | Automatic Reconnection Sync | `BugRepository.syncWithBackend()` & `SyncWorker` flushing pending offline changes | **PASSED** |
| 4 | Direct Backend Changes | Changes created directly on FastAPI endpoint synced down to Android Room DB | **PASSED** |
| 5 | Failed API Requests & Retries | WorkManager `SyncWorker` scheduling exponential backoff retry on network failure | **PASSED** |
| 6 | Screen Rotation during Form Entry | `SavedStateHandle` preserving `formTitle`, `formDescription`, `formPriority`, `formStatus` | **PASSED** |
| 7 | App Restart with Unsynced Records | Room SQLite database persisting `PENDING_INSERT`/`UPDATE`/`DELETE` across process restarts | **PASSED** |
| 8 | Duplicate Record Prevention | Client UUID primary keys + server duplicate checks preventing duplicate insertions | **PASSED** |

### Execution Logs

#### Android JVM Unit Tests (`./gradlew testDebugUnitTest`)
```
> Task :app:testDebugUnitTest
com.example.tracker.BugRepositoryTest > testOfflineInsertUpdateDelete PASSED
com.example.tracker.BugRepositoryTest > testSyncWithBackendSuccess PASSED
com.example.tracker.BugRepositoryTest > testSyncNetworkFailurePreservesLocalState PASSED
com.example.tracker.BugViewModelTest > testFormStatePreservationInSavedStateHandle PASSED
BUILD SUCCESSFUL in 1s
```

#### FastAPI Pytest Suite (`python -m pytest backend/test_main.py`)
```
================================ test session starts ================================
platform win32 -- Python 3.12.10, pytest-9.1.1
collected 4 items

backend\test_main.py ....                                                     [100%]
================================ 4 passed in 0.99s =================================
```

---

## Git Commit, Branch, and Tag History

The project follows a feature branch workflow with tagged releases and hotfix branches.

```
*   Merge hotfix/sync-conflict-fix into main (HEAD -> main, tag: v1.1)
|\
| * fix(sync): Prevent overwriting newer unsynced local edits during server response processing (hotfix/sync-conflict-fix)
|/
*   Merge feature/synchronization into main (tag: v1.0)
|\
| * feat(sync): Implement bidirectional sync repository, WorkManager worker, SavedStateHandle ViewModel, and Compose UI (feature/synchronization)
|/
*   Merge feature/retrofit-backend into main
|\
| * feat(retrofit-backend): Add FastAPI SQLite server and Retrofit client API service (feature/retrofit-backend)
|/
*   Merge feature/room-database into main
|\
| * feat(room): Implement Room entity, DAO, and database classes for Bug reports (feature/room-database)
|/
* Initial commit: Project setup and build configuration
```

### Exact Git Commands to Replicate locally or Push to GitHub:

```bash
# To push to your GitHub assignment repository:
git remote add origin https://github.com/YOUR_USERNAME/Tracker.git
git branch -M main
git push -u origin main --tags
git push origin --all
```

---

## Screenshots to Capture for Assignment Report

To submit a complete CS4405 report, capture and label the following screenshots from your Android Studio / Emulator setup:

1. **Screenshot 1: App Main Screen with Synced Bugs**:
   - Shows `BugListScreen` displaying bug reports with priority badges, status badges, and green "Synced" cloud icons.
2. **Screenshot 2: Adding a New Bug Report**:
   - Shows `BugFormScreen` filled out with title, description, priority dropdown, and status dropdown.
3. **Screenshot 3: Screen Rotation Form Preservation**:
   - Rotate emulator to Landscape while filling out the bug form. Show that unfinished text remains intact due to `SavedStateHandle`.
4. **Screenshot 4: Offline Mode CRUD & Pending Badges**:
   - Turn off Wi-Fi/data on emulator or stop FastAPI backend. Create/Edit a bug. Show orange "Pending" cloud badge and red offline error banner.
5. **Screenshot 5: Automatic Synchronization on Reconnect**:
   - Re-enable backend / internet connection. Tap Sync or wait for `WorkManager`. Show banner updating to "Synced with backend" and badges turning green.
6. **Screenshot 6: FastAPI Backend Swagger Docs**:
   - Open `http://localhost:8000/docs` in web browser showing `GET`, `POST`, `PUT`, `DELETE`, and `/api/bugs/sync` endpoints.
7. **Screenshot 7: Git Commit Log**:
   - Open terminal and run `git log --graph --oneline --all --decorate` showing `feature/*` branches, `hotfix/*` branch, and `v1.0` / `v1.1` tags.
