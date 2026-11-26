# Real-time Speech to Text

A multilingual transcription application built step by step with **React,
Spring Boot, and PostgreSQL**.

Current status: Spring Boot backend with PostgreSQL integration and
transcript create, read, update, and delete APIs implemented.
React frontend, speech recognition, and deployment are pending.

## How the pieces fit together

- **React:** displays the dashboard, captures microphone audio, and shows live
  transcription updates and saved history.
- **Spring Boot:** exposes APIs, validates requests, coordinates transcription,
  and manages transcript history.
- **PostgreSQL:** stores transcript records so they survive restarts.
- **Self-hosted speech recognition service:** runs an open-source model such as
  Whisper and returns text to Spring Boot. We will choose and explain its
  runtime at the transcription step.

The planned flow is microphone -> React -> Spring Boot -> speech model ->
Spring Boot -> React. Saving a transcript uses Spring Boot -> PostgreSQL.

The speech model is pretrained; we are building an application that integrates
it. Mixed Hindi/English accuracy and live-update delay need testing with real
speech. Incremental transcription is an implementation task, not something
guaranteed merely by choosing a model.

## Learning roadmap

| Step | Build | Learn |
| --- | --- | --- |
| 1 | Spring Boot application with a health endpoint | Maven Wrapper, application startup, controllers, HTTP, JSON |
| 2 | PostgreSQL connection and transcript table | Configuration, relational data, IDs, entities |
| 3 | Transcript CRUD endpoints | Controller/service/repository layers, validation, error handling |
| 4 | React dashboard connected to the backend | Components, state, HTTP requests, loading/error states |
| 5 | Transcribe one short audio recording | Audio formats, model integration, transcription vs translation |
| 6 | Live microphone and incremental text | Permissions, WebSockets, audio chunks, partial/final results |
| 7 | Save live sessions and manage history | Integrating recording, persistence, and the dashboard |
| 8 | Verify, deploy, and prepare the interview walkthrough | Tests, latency, HTTPS, environment variables, hosting |

Each step will be explained before its code changes. CRUD means **create,
read, update, and delete**.

## Step 1A: generate the Spring Boot project

Spring Initializr creates the starting files, dependency configuration, and
build wrapper. It saves us from writing build setup by hand.

Visit <https://start.spring.io/> and choose:

| Setting | Value |
| --- | --- |
| Project | Maven |
| Language | Java |
| Spring Boot | Current stable release; avoid SNAPSHOT and milestone versions |
| Group | `com.example` |
| Artifact | `transcription` |
| Name | `transcription` |
| Package name | `com.example.transcription` |
| Packaging | Jar |
| Java | 21 |
| Dependency | Spring Web |

Generate and extract the ZIP. Put its **contents** inside a `backend/` folder
in this repository. Check that the resulting paths include:

```text
realtime-speech-to-text/
  backend/
    pom.xml
    mvnw
    mvnw.cmd
    .mvn/
    src/
  README.md
```

Include the hidden `.mvn` folder when moving files. The `frontend/` folder will
be added when we reach React.

- `pom.xml` declares dependencies and build configuration.
- `mvnw` runs the project's Maven version on macOS/Linux. A system Maven
  installation is not required. The first run needs internet access.
- `src/main/java` contains Java application code.
- `src/main/resources` contains configuration.
- `src/test/java` contains tests.

We will add Spring Data JPA and the PostgreSQL driver at the database step,
together with their configuration. For this first step, Spring Web is enough.

## Interview explanation to develop as we build

"I used React for the dashboard and microphone controls, Spring Boot for the
API and application logic, and PostgreSQL for persistent transcript history.
The backend calls a self-hosted speech recognition model to convert audio to
text. React receives transcription updates and lets users save, view, edit,
and delete transcripts."

This describes the intended final project. As we implement it, we will record
what actually works, how it was tested, and its limitations so the final
explanation stays accurate.

## References

- [Spring's REST service guide](https://spring.io/guides/gs/rest-service/)
- [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html)
- [Vite setup guide](https://vite.dev/guide/)
