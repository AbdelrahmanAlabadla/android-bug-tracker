# Bug Tracker

CS4405 Unit 3 project

This Android app tracks bug reports. Each report has a title, description, priority, and status. You can add, edit, and delete reports offline. The app saves them with Room and uses WorkManager to sync with a small FastAPI server when a connection is available. The server stores reports in SQLite.

## Run the project

Open the project in Android Studio and install the Android 17 SDK (API 37.0) through SDK Manager. The Gradle wrapper is configured to use JDK 25.

From the project folder, start the backend in PowerShell.

```powershell
cd backend
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m uvicorn main:app --host 127.0.0.1 --port 8000
```

Run the `app` configuration on an Android emulator. The app uses `10.0.2.2:8000` to reach the server on your computer. You can also see the API at <http://localhost:8000/docs>.

## Try offline sync

For a physical phone, enable USB debugging, connect the phone, and accept the debugging prompt. Start the backend with the command above, using `--port 8001`. Then run these commands from the project folder.

```powershell
adb reverse tcp:8001 tcp:8001
.\gradlew.bat :app:installDebug -PtrackerUsb=true
```

Run `adb reverse` again if the USB connection is reset. The default build uses the emulator address.

1. Stop the backend and add a bug in the app.
2. Close and reopen the app to check that the bug is still listed.
3. Restart the backend and allow the app to retry syncing.
4. Check `GET /api/bugs` in the API docs to see the new report.

## Build and test

Run the Gradle commands from the project folder.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:bundleRelease
```

The release bundle is written to `app/build/outputs/bundle/release/app-release.aab`. It is unsigned. For distribution, use Android Studio's **Generate Signed App Bundle or APK** with your release key.

Run the backend tests from the `backend` folder with `.\.venv\Scripts\python.exe -m pytest`.
