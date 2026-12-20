# SWE 307 Big Data Project 2 — Patent Management System

> **Language:** **English** | [Türkçe (README.tr.md)](README.tr.md)

A real-time **Java Spring Boot (Gradle)** web application built for **SWE 307 Big Data Project 2**, combining:
- **MySQL (RDBMS)** for persistent relational data (**DIMS #13 — Patent Management**: `Authors`, `Patents`, `Certifications`)
- **Redis** for in-memory caching (Cache-Aside pattern for fast read response times)
- **Hadoop HDFS** (Single-Node Cluster) for distributed image/document storage
- **Ollama (`llama3.2:latest`)** for a local ChatGPT-style LLM chat interface

---

## Architecture

```mermaid
flowchart LR
    Browser["Browser (UI)"] <--> App["Spring Boot App (Tomcat :8080)"]
    App <-->|"TCP 6379 (Cache)"| Redis["Redis Cache"]
    App <-->|"TCP 3306 (SQL JOIN / CRUD)"| MySQL["MySQL RDBMS (dims_db)"]
    App <-->|"Port 9000 (Upload / Read)"| HDFS["Hadoop HDFS (/patent_app/images)"]
    App <-->|"HTTP 11434 (/api/generate)"| Ollama["Ollama Server (llama3.2:latest)"]
```

---

## Screenshots

### 1. Patent Management & JOIN Dashboard (`/`)
Displays the 3-table SQL `JOIN` (`certifications` ⋈ `authors` ⋈ `patents`), live **Redis Cache HIT / MISS** timing banner, **HDFS-backed images**, and full **CRUD** modals.

![Patent Management Dashboard](docs/screenshots/patent-dashboard.svg)

### 2. Local LLM Chat Interface (`/chat`)
Communicates with the locally running **Ollama (`llama3.2:latest`)** server over `http://localhost:11434/api/generate`.

![Ollama Local LLM Chat](docs/screenshots/ollama-chat.svg)

---

## Database Schema (DIMS #13 — Patent Management)

| Table | Columns | Description |
| :--- | :--- | :--- |
| `authors` | `id (PK)`, `name VARCHAR(16)`, `address VARCHAR(32)` | Patent authors |
| `patents` | `id (PK)`, `title VARCHAR(32)`, `description VARCHAR(64)` | Patent records |
| `certifications` | `id (PK)`, `author_id (FK)`, `patent_id (FK)`, `issue_date`, `duration`, `image_name` | Join table linking authors & patents + HDFS image filename |

**JOIN Query (`CertificationRepository`):**
```sql
SELECT c.id, a.id, a.name, a.address, p.id, p.title, p.description, c.issue_date, c.duration, c.image_name
FROM certifications c
JOIN authors a ON c.author_id = a.id
JOIN patents p ON c.patent_id = p.id
ORDER BY c.id ASC;
```

---

## Caching Strategy (CRUD: Database vs. Redis — When, Which, and Why?)

| Operation | Target | Behavior & Reason |
| :--- | :--- | :--- |
| **READ (First request — Cache MISS)** | MySQL → Redis | Key `patent:certifications:joined_list` is not in Redis. The 3-table `JOIN` executes on **MySQL (TCP 3306)** and the result is cached in **Redis (TCP 6379)** with a 10-minute TTL. |
| **READ (Subsequent requests — Cache HIT)** | Redis only | Served directly from **Redis RAM** (~1–2 ms) without hitting MySQL, dramatically improving response time. |
| **CREATE / UPDATE / DELETE** | MySQL → Redis Evict | Written to **MySQL** first for ACID durability, then the Redis cache key is **evicted (invalidated)** to prevent stale data. |
| **Image Upload / View** | Hadoop HDFS | Files are written to and streamed from `hdfs://localhost:9000/patent_app/images/` instead of storing BLOBs in MySQL. |

---

## Prerequisites (Ubuntu / WSL2)

- **Java 17** (`openjdk-17-jdk`) & **Gradle**
- **MySQL Server** (port `3306`, database `dims_db`)
- **Redis Server** (port `6379`)
- **Apache Hadoop 3.3.6** Single-Node HDFS (`hdfs://localhost:9000`)
- **Ollama** (`http://localhost:11434`) with `llama3.2:latest`

---

## Quick Start (Ubuntu / WSL2)

1. **Start all backing services:**
   ```bash
   sudo service mysql start
   sudo service redis-server start
   sudo service ssh start
   start-dfs.sh
   ollama serve > /tmp/ollama.log 2>&1 &
   ollama pull llama3.2:latest
   ```

2. **Create MySQL database (first time only):**
   ```bash
   sudo mysql -e "ALTER USER 'root'@'localhost' IDENTIFIED WITH mysql_native_password BY '123456'; CREATE DATABASE IF NOT EXISTS dims_db; FLUSH PRIVILEGES;"
   ```

3. **Run the Spring Boot application with Gradle:**
   ```bash
   gradle bootRun
   ```
   Or run the helper script:
   ```bash
   chmod +x setup_and_run_ubuntu.sh
   ./setup_and_run_ubuntu.sh
   ```

4. **Open in browser:**
   - **Page 1 (Patent Dashboard — MySQL + Redis + HDFS):** `http://localhost:8080/`
   - **Page 2 (Ollama Llama 3.2 Chat):** `http://localhost:8080/chat`
   - **Hadoop HDFS Web UI:** `http://localhost:9870/`

---

## Endpoints

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/` | Patent Certifications JOIN table with Redis cache metrics |
| `POST` | `/certifications/create` | Create Author + Patent + Certification in MySQL, upload image to HDFS, evict Redis |
| `POST` | `/certifications/update` | Update record in MySQL, optionally upload new image to HDFS, evict Redis |
| `POST` | `/certifications/delete/{id}` | Delete record from MySQL and evict Redis cache |
| `POST` | `/cache/clear` | Manually evict Redis cache to demonstrate Cache MISS vs. HIT |
| `GET` | `/hdfs/file/{fileName}` | Stream image/document directly from Hadoop HDFS |
| `GET` | `/chat` | Local LLM Chat page |
| `POST` | `/api/chat` | Proxy chat prompt to Ollama (`http://localhost:11434/api/generate`) |
