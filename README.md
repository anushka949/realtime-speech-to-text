# Real-time Speech to Text

A dashboard for dictating in Hindi, English, or a mix of both. Review the text as it arrives, save it to PostgreSQL, and edit or delete it from the same dashboard.

## Architecture

```mermaid
flowchart LR
    Browser["React dashboard and microphone"]
    Backend["Spring Boot"]
    Gemini["Google Gemini Live"]
    Database[("PostgreSQL")]

    Browser <-->|"WebSocket: audio and transcript updates"| Backend
    Backend <-->|"WebSocket: Google-hosted speech recognition"| Gemini
    Browser <-->|"REST: save, list, edit, delete"| Backend
    Backend <-->|"JPA and JDBC"| Database
```

React captures microphone audio. Spring Boot forwards it to Gemini Live and returns transcription updates to the editor. Clicking **Save transcript** sends the reviewed text to Spring Boot, which writes it to PostgreSQL. Spring Boot reads the Gemini API key on the server.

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

## Deploy a demo on Render

The root `Dockerfile` builds React and packages it inside the Spring Boot JAR.
Render serves the dashboard and WebSocket from one HTTPS address.

1. Push the deployment files to GitHub. In Render, create a **Postgres** database
   named `transcription-db`. Note the internal hostname, database name, username,
   and password from the database's **Info** page.
2. In Render, create a **Web Service** from the GitHub repository. Select
   branch `main`, runtime **Docker**, and the same region as PostgreSQL.
   Leave **Root Directory** blank and use the root Dockerfile.
3. Add these environment variables in the web service dashboard:

   | Variable | Value |
   | --- | --- |
   | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://INTERNAL_HOST:5432/DATABASE_NAME?sslmode=require` |
   | `SPRING_DATASOURCE_USERNAME` | The hosted PostgreSQL username |
   | `DB_PASSWORD` | The hosted PostgreSQL password |
   | `GEMINI_API_KEY` | Your Gemini API key |

4. Set the health check path to `/api/health` and click **Deploy Web Service**.
   Wait for Render to mark the service live.
5. Open the `onrender.com` URL and run the Hindi-English microphone demo.
   Confirm that a saved transcript survives a refresh.

The deployment uses a separate PostgreSQL database. Local transcript history
stays on your machine. Render's free Postgres expires after 30 days, and a free
web service can take a minute to start after being idle.
