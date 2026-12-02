# Real-time Speech to Text

A dashboard for dictating in Hindi, English, or a mix of both. Review the text as it arrives, save it to PostgreSQL, and edit or delete it from the same dashboard.

[Open the live demo](https://realtime-speech-to-text-kkbm.onrender.com/)

## Architecture

```mermaid
flowchart LR
    subgraph Browser["Browser / React"]
        Mic["Microphone stream"]
        Worklet["AudioWorklet"]
        Recorder["MediaRecorder"]
        Editor["Transcript editor"]
        History["Saved history and audio player"]
        Mic --> Worklet
        Mic --> Recorder
    end

    subgraph Backend["Spring Boot"]
        Live["Live transcription WebSocket"]
        API["Transcript REST API"]
    end

    Gemini["Google Gemini Live"]
    Database[("PostgreSQL: transcripts and audio metadata")]
    Storage[("Disk: recorded audio files")]

    Worklet -->|"PCM chunks over WebSocket"| Live
    Live <-->|"Live audio and transcript text"| Gemini
    Live -->|"Transcript updates"| Editor
    Recorder -->|"Playable clip after Stop"| Editor
    Editor -->|"POST or PUT: text and audio files on Save"| API
    API <-->|"Read and write transcript records via JPA"| Database
    API <-->|"Write and read clips via AudioStorageService"| Storage
    History -->|"GET /api/transcripts and recording URLs"| API
    API -->|"Transcript list and audio responses"| History
```

React uses one microphone stream for live transcription and recording. The AudioWorklet sends PCM audio over the existing WebSocket to Spring Boot, which forwards it to Gemini Live and returns text to the editor. The browser's MediaRecorder creates a playable clip each time you stop the microphone.

Preview clips before saving. **Save transcript** or **Save changes** uploads the reviewed text and any new clips in one multipart request. Spring Boot stores audio files in `uploads/audio` relative to its working directory by default and links them to the transcript in PostgreSQL. The first clip uses the transcript's audio columns and further clips use the `transcript_additional_recordings` table. Saved clips play directly from transcript history. For hosted deployments, set `AUDIO_STORAGE_DIR` to a mounted persistent volume.

Use the dashboard header button to switch between light and dark mode. The browser remembers your selection.

## Run locally on Windows

You need **JDK 21**, **Node.js 22.12 or newer**, a running **PostgreSQL** instance, and a Gemini API key with access to `gemini-3.1-flash-live-preview`. Open PowerShell at the repository root for each set of commands.

### 1. Prepare PostgreSQL

For a fresh installation, connect as the PostgreSQL administrator in pgAdmin or psql. Run these statements separately. Choose your own password and replace `your-local-db-password`.

```sql
CREATE ROLE transcription_user LOGIN PASSWORD 'your-local-db-password';
CREATE DATABASE transcription_db OWNER transcription_user;
```

If the role and database already exist, use their current credentials. The default database address is `localhost:5432`. For a different setup, set `SPRING_DATASOURCE_URL` and `SPRING_DATASOURCE_USERNAME` in your backend environment.

If you already have the project-local PostgreSQL installation under `data`, check its status with:

```powershell
.\data\postgresql\pgsql\bin\pg_ctl.exe -D .\data\postgresql\cluster status
```

If it is stopped, run:

```powershell
.\data\postgresql\pgsql\bin\pg_ctl.exe -D .\data\postgresql\cluster -l .\data\postgresql\server.log -w start
```

### 2. Configure and start Spring Boot

In **Terminal 1**, enter the backend folder and copy the example on first setup:

```powershell
cd .\backend
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

Open `backend/.env` in your editor. Set `DB_PASSWORD` to the password for `transcription_user` and `GEMINI_API_KEY` to your key. The file is ignored by Git. You can optionally set `GEMINI_LIVE_MODEL` for another supported Live model.

Check that Maven uses Java 21, then start Spring Boot:

```powershell
.\mvnw.cmd -version
.\mvnw.cmd spring-boot:run
```

If Maven reports an older Java version, set `$env:JAVA_HOME` to your JDK 21 installation directory and repeat the commands. Leave Terminal 1 open once you see `Started TranscriptionApplication`. The backend listens on port `8080`.

### 3. Start React

In **Terminal 2**, run:

```powershell
cd .\frontend
npm.cmd ci
npm.cmd run dev
```

Open the **Local** URL printed by Vite, usually [http://localhost:5173/](http://localhost:5173/). Vite forwards both the REST requests and WebSocket connection to Spring Boot during local development.

### 4. Try the demo

1. Click **Start microphone**, allow access, and wait for **Listening**.
2. Say “आज की meeting starts at ten.” Check that the draft includes both Hindi and English words.
3. Click **Stop microphone**, correct the draft if needed, then click **Save transcript**.
4. Refresh and confirm that your transcript appears under **Saved transcripts**. Try editing and deleting the test entry.   