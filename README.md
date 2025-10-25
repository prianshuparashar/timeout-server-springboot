# TimeoutServer

> A Spring Boot backend server in Kotlin for testing HTTP timeout scenarios

[![Kotlin](https://img.shields.io/badge/Kotlin-1.9.0-blue.svg)](https://kotlinlang.org)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.1.0-green.svg)](https://spring.io/projects/spring-boot)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

## Overview

TimeoutServer provides configurable endpoints that simulate slow network conditions to test both client-side and
server-side timeout handling. Perfect for testing Android/iOS apps, HTTP clients, or any system that needs to handle
network timeouts gracefully.

**Key Features:**

- Simulates slow data transmission with configurable delays
- Detailed logging with timestamps for debugging
- Easy configuration via application.yml
- Built-in HTTP test files for quick validation
- Designed for Android client timeout testing

---

## Quick Start

### Prerequisites

- Java 17 or higher
- Gradle (wrapper included)

### Running the Server

```bash
# Windows
gradlew.bat bootRun

# Linux/Mac
./gradlew bootRun
```

Server starts on `http://localhost:8080`

### Verify It's Running

```bash
curl http://localhost:8080/api/ping
# Response: {"response":"pong"}
```

---

## API Endpoints

### 1. Ping

```http
GET /api/ping
```

Simple connectivity test endpoint.

**Response:**

```json
{
  "response": "pong"
}
```

---

### 2. Download - Slow Server

```http
GET /api/download/slow-server?delayBetweenChunks=6000
```

Simulates a slow server sending data with delays between chunks.

**Parameters:**

| Parameter            | Type | Default | Description                            |
|----------------------|------|---------|----------------------------------------|
| `delayBetweenChunks` | Long | 6000    | Delay in ms between sending each chunk |

**Behavior:**

- Sends 10 chunks of 1KB each
- Introduces configurable delay between chunks
- Logs each operation with timestamp

**Use Case:** Test client READ TIMEOUT  
If client timeout (5s) < server delay (6s) → Client times out ❌

**Example:**

```bash
# Default 6-second delays
curl http://localhost:8080/api/download/slow-server

# Custom 2-second delays  
curl http://localhost:8080/api/download/slow-server?delayBetweenChunks=2000
```

---

### 3. Upload - Slow Server Read

```http
POST /api/upload/slow-server?delayBetweenReads=6000
Content-Type: application/octet-stream

<binary data>
```

Simulates a slow server reading upload data with delays between reads.

**Parameters:**

| Parameter | Type | Default | Description |
|-----------|------|---------|-------------|
| `delayBetweenReads` | Long | 6000 | Delay in ms between reading each chunk |

**Behavior:**

- Reads request body in 1KB chunks
- Introduces configurable delay between reads
- Returns total bytes received and chunk count

**Use Case:** Test client WRITE TIMEOUT  
If client timeout (5s) < server delay (6s) → Client times out ❌

**Response:**

```json
{
  "status": "success",
  "bytesReceived": 10240,
  "chunkCount": 10,
  "delayBetweenReads": 6000
}
```

**Example:**

```bash
curl -X POST \
  -H "Content-Type: application/octet-stream" \
  --data-binary @testfile.txt \
  "http://localhost:8080/api/upload/slow-server?delayBetweenReads=3000"
```

---

## Configuration

The server's timeout behavior is controlled via `application.yml`:

```yaml
server:
  port: 8080
  tomcat:
    connection-timeout: 10000      # 10s - Server read timeout
    keep-alive-timeout: 60000      # 60s - Keep-alive timeout
    threads:
      max: 200
      min-spare: 10

spring:
  mvc:
    async:
      request-timeout: 60000        # 60s - Async request timeout
```

---

## Testing

### Using HTTP Test Files

IntelliJ IDEA users can use the included HTTP files:

**`api-tests.http`** - Basic endpoint tests

- Quick verification of all endpoints
- Various delay configurations
- Different payload sizes

**`SERVER-TIMEOUT-TESTS.http`** - Advanced timeout scenarios

- Server read timeout tests (upload)
- Server write timeout tests (download)
- Detailed test instructions

**Usage:** Open file in IntelliJ → Click ▶️ icon next to any request

---

### Server-Side Timeout Testing

Test how the server itself handles slow clients using `curl`:

#### Test 1: Server Read Timeout (Slow Upload)

```bash
# Create 1MB test file
fsutil file createnew testfile.bin 1048576  # Windows
dd if=/dev/zero of=testfile.bin bs=1M count=1  # Linux/Mac

# Upload at 100 bytes/sec (very slow - will timeout)
curl -v --limit-rate 100 -X POST \
  -H "Content-Type: application/octet-stream" \
  --data-binary @testfile.bin \
  "http://localhost:8080/api/upload/slow-server?delayBetweenReads=0"
```

**Expected:** Server times out after ~10 seconds (`connection-timeout`)

**Fix:** Increase timeout in `application.yml`:

```yaml
server:
  tomcat:
    connection-timeout: 60000  # Increase to 60 seconds
```

#### Test 2: Server Write Timeout (Slow Download)

```bash
# Download at 500 bytes/sec (very slow)
curl -v --limit-rate 500 \
  "http://localhost:8080/api/download/slow-server?delayBetweenChunks=1000" \
  -o output.bin
```

**Expected:** Server write blocks when client reads too slowly. Watch server logs for timing anomalies.

---

## Understanding Timeout Scenarios

### Client-Side Timeouts (Android App Testing)

```
┌─────────┐                    ┌─────────┐
│ Android │ ←── download ───── │  Server │
│  Client │                    │ (slow)  │
└─────────┘                    └─────────┘
Timeout: 5s                    Delay: 6s/chunk

Result: Client READ timeout ❌
```

```
┌─────────┐                    ┌─────────┐
│ Android │ ──── upload ─────→ │  Server │
│ Client  │                    │ (slow)  │
└─────────┘                    └─────────┘
Timeout: 5s                    Delay: 6s/read

Result: Client WRITE timeout ❌
```

### Server-Side Timeouts

**Server Read Timeout (Upload)**
```
┌─────────┐                    ┌─────────┐
│  Client │ ── upload (100B/s)→│  Server │
│ (slow)  │                    │         │
└─────────┘                    └─────────┘
                               Timeout: 10s

Result: Server READ timeout ❌
```

**Server Write Timeout (Download)**
```
┌─────────┐                    ┌─────────┐
│  Client │ ←── download ────  │  Server │
│ (slow)  │    (500 B/s read)  │         │
└─────────┘                    └─────────┘
Client reads slowly            Server write blocks
TCP buffer fills               

Result: Server WRITE timeout ❌
```

---

## Logging

All operations are logged with timestamps for easy debugging:

```
[SERVER] 2025-10-25 14:32:15.123 - Download Slow Server started - delayBetweenChunks: 6000ms
[SERVER] 2025-10-25 14:32:15.124 - Sending chunk 1/10 (1024 bytes)
[SERVER] 2025-10-25 14:32:15.125 - Delaying for 6000ms before next chunk
[SERVER] 2025-10-25 14:32:21.126 - Sending chunk 2/10 (1024 bytes)
...
[SERVER] 2025-10-25 14:32:55.150 - Download Slow Server completed - Total: 10240 bytes
```

---

## Project Structure

```
TimeoutServer/
├── src/
│   └── main/
│       ├── kotlin/com/example/timeoutserver/
│       │   ├── TimeoutServerApplication.kt
│       │   └── controller/
│       │       └── TimeoutController.kt
│       └── resources/
│           └── application.yml
├── api-tests.http
├── SERVER-TIMEOUT-TESTS.http
├── build.gradle.kts
├── .gitignore
└── README.md
```

---

## Building & Development

```bash
# Build the project
./gradlew build

# Run tests
./gradlew test

# Create JAR
./gradlew bootJar

# Clean build
./gradlew clean build
```

---

## Troubleshooting

| Issue                    | Solution                                                            |
|--------------------------|---------------------------------------------------------------------|
| Port 8080 already in use | Change `server.port` in `application.yml`                           |
| Java version error       | Ensure Java 17+ is installed (`java -version`)                      |
| Timeouts not working     | Check server logs for exact timing; TCP buffering may delay effects |
| curl not found (Windows) | Use Git Bash or install from https://curl.se/windows/               |

---

## Related Projects

**[Android Timeout Client](https://github.com/prianshuparashar/timeout-client-android)** - Companion app that uses this server to test OkHttp timeout configurations

- Tests readTimeout, writeTimeout, and callTimeout
- Demonstrates proper timeout exception handling
- Real-world timeout scenario examples

---

**Built with ❤️ using Kotlin and Spring Boot**

**⭐ If you find this project helpful, please consider giving it a star!**

