# SWE 307 Büyük Veri Projesi 2 — Patent Yönetim Sistemi

> **Dil:** [English (README.md)](README.md) | **Türkçe**

**SWE 307 Big Data Project 2** kapsamında geliştirilen, **Java Spring Boot (Gradle)** tabanlı gerçek zamanlı bilgi sistemi:
- **MySQL (RDBMS):** Kalıcı ilişkisel veri depolama (**DIMS #13 — Patent Management**: `Authors`, `Patents`, `Certifications`)
- **Redis:** Bellek içi önbellekleme (*Cache-Aside* deseni ile hızlı okuma yanıt süreleri)
- **Hadoop HDFS** (Tek Düğümlü / Single-Node Küme): Dağıtık görsel ve belge depolama
- **Ollama (`llama3.2:latest`):** Yerel çalışan ChatGPT benzeri yapay zeka sohbet arayüzü

---

## Sistem Mimarisi

```mermaid
flowchart LR
    Browser["Tarayıcı (Arayüz)"] <--> App["Spring Boot Uygulaması (Tomcat :8080)"]
    App <-->|"TCP 6379 (Önbellek)"| Redis["Redis Cache"]
    App <-->|"TCP 3306 (SQL JOIN / CRUD)"| MySQL["MySQL RDBMS (dims_db)"]
    App <-->|"Port 9000 (Yükle / Oku)"| HDFS["Hadoop HDFS (/patent_app/images)"]
    App <-->|"HTTP 11434 (/api/generate)"| Ollama["Ollama Sunucusu (llama3.2:latest)"]
```

---

## Arayüz Ekran Görüntüleri

### 1. Patent Yönetimi ve JOIN Tablosu (`/`)
3 tablolu SQL `JOIN` (`certifications` ⋈ `authors` ⋈ `patents`) sonucunu, canlı **Redis Cache HIT / MISS** yanıt süresi panelini, **HDFS üzerinden gelen görselleri** ve tam **CRUD** işlemlerini gösterir.

![Patent Yönetim Paneli](docs/screenshots/patent-dashboard.svg)

### 2. Yerel LLM Sohbet Ekranı (`/chat`)
Bilgisayarda yerel olarak çalışan **Ollama (`llama3.2:latest`)** sunucusuyla `http://localhost:11434/api/generate` üzerinden haberleşir.

![Ollama Yerel LLM Sohbet Ekranı](docs/screenshots/ollama-chat.svg)

---

## Veri Tabanı Şeması (DIMS #13 — Patent Management)

| Tablo | Sütunlar | Açıklama |
| :--- | :--- | :--- |
| `authors` | `id (PK)`, `name VARCHAR(16)`, `address VARCHAR(32)` | Patent yazarları |
| `patents` | `id (PK)`, `title VARCHAR(32)`, `description VARCHAR(64)` | Patent kayıtları |
| `certifications` | `id (PK)`, `author_id (FK)`, `patent_id (FK)`, `issue_date`, `duration`, `image_name` | Yazar ve patentleri birleştiren JOIN tablosu + HDFS görsel dosya adı |

**JOIN Sorgusu (`CertificationRepository`):**
```sql
SELECT c.id, a.id, a.name, a.address, p.id, p.title, p.description, c.issue_date, c.duration, c.image_name
FROM certifications c
JOIN authors a ON c.author_id = a.id
JOIN patents p ON c.patent_id = p.id
ORDER BY c.id ASC;
```

---

## Önbellekleme Mantığı (CRUD: Veri Tabanı mı Redis mi — Ne Zaman, Hangisi ve Neden?)

| İşlem | Hedef | Çalışma Mantığı ve Nedeni |
| :--- | :--- | :--- |
| **READ (İlk Okuma — Cache MISS)** | MySQL → Redis | `patent:certifications:joined_list` anahtarı Redis'te yoktur. 3 tablolu `JOIN` sorgusu **MySQL (TCP 3306)** üzerinde çalışır ve sonuç 10 dakikalık TTL ile **Redis (TCP 6379)** belleğine yazılır. |
| **READ (Sonraki Okumalar — Cache HIT)** | Sadece Redis | Veri MySQL'e hiç gitmeden doğrudan **Redis RAM** üzerinden (~1–2 ms) okunur, yanıt süresi ciddi şekilde hızlanır. |
| **CREATE / UPDATE / DELETE** | MySQL → Redis Temizle | ACID veri bütünlüğü için değişiklik önce **MySQL**'e yazılır, ardından bayat veri (*stale data*) oluşmaması için Redis önbelleği **temizlenir (Cache Evict)**. |
| **Görsel Yükleme / Okuma** | Hadoop HDFS | Dosyalar MySQL'i şişirmemek için doğrudan `hdfs://localhost:9000/patent_app/images/` dizinine yazılır ve oradan okunur. |

---

## Gereksinimler (Ubuntu / WSL2)

- **Java 17** (`openjdk-17-jdk`) ve **Gradle**
- **MySQL Server** (port `3306`, veri tabanı: `dims_db`)
- **Redis Server** (port `6379`)
- **Apache Hadoop 3.3.6** Single-Node HDFS (`hdfs://localhost:9000`)
- **Ollama** (`http://localhost:11434`) ve `llama3.2:latest` modeli

---

## Kurulum ve Çalıştırma (Ubuntu / WSL2)

1. **Tüm servisleri başlatın:**
   ```bash
   sudo service mysql start
   sudo service redis-server start
   sudo service ssh start
   start-dfs.sh
   ollama serve > /tmp/ollama.log 2>&1 &
   ollama pull llama3.2:latest
   ```

2. **MySQL veri tabanını oluşturun (ilk kurulumda bir kez):**
   ```bash
   sudo mysql -e "ALTER USER 'root'@'localhost' IDENTIFIED WITH mysql_native_password BY '123456'; CREATE DATABASE IF NOT EXISTS dims_db; FLUSH PRIVILEGES;"
   ```

3. **Spring Boot uygulamasını Gradle ile çalıştırın:**
   ```bash
   gradle bootRun
   ```
   Veya hazır başlatma betiğini kullanın:
   ```bash
   chmod +x setup_and_run_ubuntu.sh
   ./setup_and_run_ubuntu.sh
   ```

4. **Tarayıcıdan açın:**
   - **1. Sayfa (Patent Paneli — MySQL + Redis + HDFS):** `http://localhost:8080/`
   - **2. Sayfa (Ollama Llama 3.2 Sohbet):** `http://localhost:8080/chat`
   - **Hadoop HDFS Web Arayüzü:** `http://localhost:9870/`

---

## Uç Noktalar (Endpoints)

| Metot | Yol (Endpoint) | Açıklama |
| :--- | :--- | :--- |
| `GET` | `/` | Patent Sertifikaları JOIN tablosu ve Redis önbellek metrikleri |
| `POST` | `/certifications/create` | MySQL'e yeni kayıt ekler, görseli HDFS'e yükler, Redis önbelleğini temizler |
| `POST` | `/certifications/update` | Kaydı MySQL'de günceller, isteğe bağlı yeni görseli HDFS'e yükler, Redis'i temizler |
| `POST` | `/certifications/delete/{id}` | Kaydı MySQL'den siler ve Redis önbelleğini temizler |
| `POST` | `/cache/clear` | Cache MISS / HIT farkını göstermek için Redis önbelleğini manuel temizler |
| `GET` | `/hdfs/file/{fileName}` | Görseli/belgeyi doğrudan Hadoop HDFS üzerinden tarayıcıya sunar |
| `GET` | `/chat` | Yerel LLM sohbet sayfası |
| `POST` | `/api/chat` | Kullanıcı mesajını Ollama (`http://localhost:11434/api/generate`) sunucusuna iletir |
