package com.swe307.patent.service;

import com.swe307.patent.dto.PatentCertificationDTO;
import com.swe307.patent.entity.Author;
import com.swe307.patent.entity.Certification;
import com.swe307.patent.entity.Patent;
import com.swe307.patent.repository.AuthorRepository;
import com.swe307.patent.repository.CertificationRepository;
import com.swe307.patent.repository.PatentRepository;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

@Service
public class PatentManagementService {

    private static final String REDIS_CACHE_KEY = "patent:certifications:joined_list";

    private final AuthorRepository authorRepository;
    private final PatentRepository patentRepository;
    private final CertificationRepository certificationRepository;
    private final RedisTemplate<String, Object> redisTemplate;

    // Son işlemin nereden geldiğini ve süresini arayüzde göstermek için durum alanları
    private String lastDataSource = "Henüz sorgu yapılmadı";
    private long lastQueryTimeMs = 0;
    private String lastOperationExplanation = "";

    public PatentManagementService(
            AuthorRepository authorRepository,
            PatentRepository patentRepository,
            CertificationRepository certificationRepository,
            RedisTemplate<String, Object> redisTemplate) {
        this.authorRepository = authorRepository;
        this.patentRepository = patentRepository;
        this.certificationRepository = certificationRepository;
        this.redisTemplate = redisTemplate;
    }

    /**
     * READ İşlemi: Önce Redis Cache kontrol edilir (Cache-Aside Pattern).
     * - Redis'te varsa (CACHE HIT): MySQL'e hiç gitmeden doğrudan bellekten (RAM) çok hızlı döner.
     * - Redis'te yoksa (CACHE MISS): MySQL'de 3 tablo JOIN sorgusu çalıştırılır ve sonuç Redis'e yazılır.
     */
    @SuppressWarnings("unchecked")
    public List<PatentCertificationDTO> getAllJoinedCertifications() {
        long start = System.nanoTime();
        try {
            Object cached = redisTemplate.opsForValue().get(REDIS_CACHE_KEY);
            if (cached instanceof List<?>) {
                this.lastQueryTimeMs = Math.max(1, (System.nanoTime() - start) / 1_000_000);
                this.lastDataSource = "REDIS CACHE (Cache HIT - TCP 6379)";
                this.lastOperationExplanation =
                        "READ işlemi: Veri daha önce önbelleğe alındığı için MySQL'e gitmeden doğrudan Redis RAM üzerinden "
                        + this.lastQueryTimeMs + " ms içinde okundu.";
                return (List<PatentCertificationDTO>) cached;
            }
        } catch (Exception e) {
            System.err.println("[REDIS UYARISI] Redis okunamadi: " + e.getMessage());
        }

        // Cache MISS -> MySQL RDBMS'den JOIN ile çek
        List<PatentCertificationDTO> dbList = certificationRepository.findAllJoinedCertifications();
        try {
            redisTemplate.opsForValue().set(REDIS_CACHE_KEY, dbList, Duration.ofMinutes(10));
        } catch (Exception e) {
            System.err.println("[REDIS UYARISI] Redis'e yazilamadi: " + e.getMessage());
        }
        this.lastQueryTimeMs = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        this.lastDataSource = "MySQL RDBMS (Cache MISS -> Redis'e Kaydedildi - TCP 3306)";
        this.lastOperationExplanation =
                "READ işlemi (Cache Miss): Veri Redis'te bulunamadı. MySQL üzerinde (Authors JOIN Certifications JOIN Patents) "
                + "sorgusu çalıştırıldı (" + this.lastQueryTimeMs + " ms) ve sonraki okumalar için Redis'e önbelleklendi.";
        return dbList;
    }

    /**
     * CREATE İşlemi: Yeni Author, Patent ve Certification oluşturur.
     * Kalıcılık (ACID) için MySQL'e yazar ve eski önbellek verisi bayatlamasın diye Redis Cache'i temizler (Cache Eviction).
     */
    @Transactional
    public void createPatentAssignment(
            String authorName,
            String authorAddress,
            String patentTitle,
            String patentDescription,
            LocalDate issueDate,
            Integer duration,
            String imageName) {

        long start = System.nanoTime();

        Author author = new Author();
        author.setName(truncate(authorName, 16));
        author.setAddress(truncate(authorAddress, 32));
        author = authorRepository.save(author);

        Patent patent = new Patent();
        patent.setTitle(truncate(patentTitle, 32));
        patent.setDescription(truncate(patentDescription, 64));
        patent = patentRepository.save(patent);

        Certification cert = new Certification(
                author,
                patent,
                issueDate != null ? issueDate : LocalDate.now(),
                duration != null ? duration : 10,
                (imageName != null && !imageName.isBlank()) ? imageName : "patent_101.png"
        );
        certificationRepository.save(cert);

        evictRedisCache();
        long elapsed = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        this.lastDataSource = "MySQL WRITE + Redis Cache Evict";
        this.lastQueryTimeMs = elapsed;
        this.lastOperationExplanation =
                "CREATE işlemi: Yeni kayıt kalıcı olması için MySQL RDBMS'e yazıldı (" + elapsed + " ms) ve "
                + "eski (stale) veriyi önlemek için Redis önbelleği temizlendi (Invalidate/Evict).";
    }

    /**
     * UPDATE İşlemi: Mevcut sertifika/patent kaydını MySQL'de günceller ve Redis önbelleğini sıfırlar.
     */
    @Transactional
    public void updateCertification(
            Integer certId,
            String authorName,
            String authorAddress,
            String patentTitle,
            String patentDescription,
            LocalDate issueDate,
            Integer duration,
            String newImageName) {

        long start = System.nanoTime();
        Certification cert = certificationRepository.findById(certId)
                .orElseThrow(() -> new IllegalArgumentException("Sertifika bulunamadı ID: " + certId));

        Author author = cert.getAuthor();
        author.setName(truncate(authorName, 16));
        author.setAddress(truncate(authorAddress, 32));
        authorRepository.save(author);

        Patent patent = cert.getPatent();
        patent.setTitle(truncate(patentTitle, 32));
        patent.setDescription(truncate(patentDescription, 64));
        patentRepository.save(patent);

        if (issueDate != null) {
            cert.setIssueDate(issueDate);
        }
        if (duration != null) {
            cert.setDuration(duration);
        }
        if (newImageName != null && !newImageName.isBlank()) {
            cert.setImageName(newImageName);
        }
        certificationRepository.save(cert);

        evictRedisCache();
        long elapsed = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        this.lastDataSource = "MySQL UPDATE + Redis Cache Evict";
        this.lastQueryTimeMs = elapsed;
        this.lastOperationExplanation =
                "UPDATE işlemi: Kayıt (ID=" + certId + ") MySQL RDBMS üzerinde güncellendi (" + elapsed + " ms) ve "
                + "tutarsızlığı önlemek için Redis önbelleği silindi.";
    }

    /**
     * DELETE İşlemi: Kaydı MySQL'den siler ve Redis önbelleğini temizler.
     */
    @Transactional
    public void deleteCertification(Integer certId) {
        long start = System.nanoTime();
        certificationRepository.deleteById(certId);
        evictRedisCache();
        long elapsed = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        this.lastDataSource = "MySQL DELETE + Redis Cache Evict";
        this.lastQueryTimeMs = elapsed;
        this.lastOperationExplanation =
                "DELETE işlemi: Kayıt (ID=" + certId + ") MySQL RDBMS'den silindi (" + elapsed + " ms) ve "
                + "Redis önbelleği temizlendi.";
    }

    public void evictRedisCache() {
        try {
            redisTemplate.delete(REDIS_CACHE_KEY);
        } catch (Exception e) {
            System.err.println("[REDIS UYARISI] Cache silinemedi: " + e.getMessage());
        }
    }

    public boolean isKeyCachedInRedis() {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(REDIS_CACHE_KEY));
        } catch (Exception e) {
            return false;
        }
    }

    public String getLastDataSource() {
        return lastDataSource;
    }

    public long getLastQueryTimeMs() {
        return lastQueryTimeMs;
    }

    public String getLastOperationExplanation() {
        return lastOperationExplanation;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) return "";
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
