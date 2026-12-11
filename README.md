# Making RESTCONF Calls with Java

**Course:** Network Management System (NMS)  
**Implementation:** Java 21, JDK `HttpClient`, JDK `HttpServer`, XML and YANG  
**Project type:** Educational local RESTCONF-style client/server demonstration

## Important scope note

This repository contains a small local mock server for learning and demonstrating RESTCONF concepts. It is **not** a complete RFC 8040 implementation and does not configure a physical router. The server listens only on `127.0.0.1` and stores one interface in memory. Its state resets when the server restarts.

## Features

- Java HTTP client using `java.net.http.HttpClient`
- Local mock server using `com.sun.net.httpserver.HttpServer`
- YANG model for an `interfaces` container and keyed `interface` list
- XML request and response bodies
- Demonstrates GET, POST, PUT and DELETE
- Checks HTTP success and error status codes
- Reads back and verifies the interface description
- Handles duplicate creation (409) and missing resources (404)

## Requirements

- JDK 21 or newer
- Windows 11 PowerShell (or another terminal with Java tools on PATH)
- VS Code is recommended, but not required
- No third-party Java libraries are required

Check Java:

```powershell
java -version
javac -version
```

## Project structure

```text
NMS-RESTCONF-Java/
├── src/
│   ├── MockRouter.java
│   └── RestconfClient.java
├── yang/
│   └── demo-interfaces.yang
├── docs/
│   └── ARCHITECTURE.md
├── scripts/
│   ├── compile.ps1
│   ├── run-server.ps1
│   └── run-client.ps1
├── .gitignore
└── README.md
```

## Run on Windows 11

Open this folder in VS Code. Open **two** integrated terminals, and make sure both terminals are in the repository root.

### Terminal 1 — compile and start the mock server

```powershell
.\scripts\compile.ps1
.\scripts\run-server.ps1
```

Leave this terminal running. It should display that the mock router is listening on `127.0.0.1:8085`.

### Terminal 2 — run the Java client

```powershell
.\scripts\run-client.ps1
```

The client performs the following sequence:

1. GET the initially empty interface collection (200).
2. POST `Loopback100` (201).
3. GET the created entry (200) and verify its description.
4. POST the same key again (409).
5. PUT the description leaf (204).
6. GET the entry again (200) and verify the updated description.
7. DELETE the entry (204).
8. GET the deleted entry (404).

The client prints PASS messages and a final summary if all checks succeed.

Stop the server with **Ctrl+C** in Terminal 1.

## Run without scripts

From the repository root:

```powershell
New-Item -ItemType Directory -Force out | Out-Null
javac -d out src\MockRouter.java src\RestconfClient.java
```

Terminal 1:

```powershell
java -cp out MockRouter
```

Terminal 2:

```powershell
java -cp out RestconfClient
```

## Change the port

The default port is `8085`. If it is already in use, start both processes with the same alternate port. Example:

```powershell
java -Drestconf.port=18085 -cp out MockRouter
```

In the second terminal:

```powershell
java -Drestconf.port=18085 -cp out RestconfClient
```

## Troubleshooting

- **`javac` is not recognized:** install JDK 21 and add its `bin` directory to PATH, then restart VS Code.
- **Connection refused:** start the mock server first and confirm both processes use the same port.
- **Address already in use:** choose another port using the instructions above.
- **PowerShell script blocked:** run the commands in the “Run without scripts” section instead.

## Before academic submission

- Replace this README's generic course-project description with your own details where appropriate.
- Add your own name, SRN, section, guide and team details to your independently prepared report.
- Run the project yourself and capture genuine screenshots from your computer.
- Record a short video showing the server terminal and the client executing successfully.
- Do not claim real-router testing, HTTPS, authentication, full RFC 8040 compliance, or features that have not been implemented and tested.
- Follow your faculty's rules on individual work, team work and acknowledgement of assistance.
