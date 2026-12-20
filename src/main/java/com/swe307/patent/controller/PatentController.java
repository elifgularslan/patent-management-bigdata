package com.swe307.patent.controller;

import com.swe307.patent.dto.PatentCertificationDTO;
import com.swe307.patent.service.HdfsService;
import com.swe307.patent.service.OllamaService;
import com.swe307.patent.service.PatentManagementService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class PatentController {

    private final PatentManagementService patentService;
    private final HdfsService hdfsService;
    private final OllamaService ollamaService;

    public PatentController(
            PatentManagementService patentService,
            HdfsService hdfsService,
            OllamaService ollamaService) {
        this.patentService = patentService;
        this.hdfsService = hdfsService;
        this.ollamaService = ollamaService;
    }

    /**
     * SAYFA 1: Patent Management (Authors - Patents - Certifications JOIN Tablosu,
     * Redis Cache Performans Gösterimi, HDFS Görsel Gösterimi ve CRUD İşlemleri)
     */
    @GetMapping("/")
    public String index(Model model) {
        List<PatentCertificationDTO> certifications = patentService.getAllJoinedCertifications();
        model.addAttribute("certifications", certifications);
        model.addAttribute("lastDataSource", patentService.getLastDataSource());
        model.addAttribute("lastQueryTimeMs", patentService.getLastQueryTimeMs());
        model.addAttribute("lastExplanation", patentService.getLastOperationExplanation());
        model.addAttribute("isRedisCached", patentService.isKeyCachedInRedis());
        model.addAttribute("isHdfsOnline", hdfsService.isHdfsOnline());
        return "index";
    }

    /**
     * CREATE: Yeni Yazar + Patent + Sertifika (JOIN Kaydı) ve HDFS Görsel Yükleme
     */
    @PostMapping("/certifications/create")
    public String createCertification(
            @RequestParam String authorName,
            @RequestParam String authorAddress,
            @RequestParam String patentTitle,
            @RequestParam String patentDescription,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate issueDate,
            @RequestParam Integer duration,
            @RequestParam(required = false) MultipartFile imageFile,
            RedirectAttributes redirectAttributes) {

        String uploadedFileName = "patent_101.png";
        try {
            if (imageFile != null && !imageFile.isEmpty()) {
                uploadedFileName = hdfsService.uploadFileToHdfs(imageFile);
            }
            patentService.createPatentAssignment(
                    authorName, authorAddress, patentTitle, patentDescription, issueDate, duration, uploadedFileName);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Yeni kayıt MySQL'e eklendi, görsel HDFS'e (" + uploadedFileName + ") yüklendi ve Redis önbelleği yenilendi!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Kayıt sırasında hata: " + e.getMessage());
        }
        return "redirect:/";
    }

    /**
     * UPDATE: Mevcut Kaydı Güncelleme (MySQL + Redis Evict + İsteğe Bağlı Yeni HDFS Görseli)
     */
    @PostMapping("/certifications/update")
    public String updateCertification(
            @RequestParam Integer certificationId,
            @RequestParam String authorName,
            @RequestParam String authorAddress,
            @RequestParam String patentTitle,
            @RequestParam String patentDescription,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate issueDate,
            @RequestParam Integer duration,
            @RequestParam(required = false) MultipartFile imageFile,
            RedirectAttributes redirectAttributes) {

        try {
            String newImageName = null;
            if (imageFile != null && !imageFile.isEmpty()) {
                newImageName = hdfsService.uploadFileToHdfs(imageFile);
            }
            patentService.updateCertification(
                    certificationId, authorName, authorAddress, patentTitle, patentDescription,
                    issueDate, duration, newImageName);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Kayıt #" + certificationId + " MySQL'de güncellendi ve Redis Cache temizlendi!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Güncelleme hatası: " + e.getMessage());
        }
        return "redirect:/";
    }

    /**
     * DELETE: Kaydı MySQL'den Silme ve Redis Önbelleğini Temizleme
     */
    @PostMapping("/certifications/delete/{id}")
    public String deleteCertification(@PathVariable Integer id, RedirectAttributes redirectAttributes) {
        try {
            patentService.deleteCertification(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Kayıt #" + id + " MySQL'den silindi ve Redis Cache temizlendi!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Silme hatası: " + e.getMessage());
        }
        return "redirect:/";
    }

    /**
     * Manuel Redis Cache Temizleme (Cache Miss / Hit farkını hocaya canlı göstermek için)
     */
    @PostMapping("/cache/clear")
    public String clearCache(RedirectAttributes redirectAttributes) {
        patentService.evictRedisCache();
        redirectAttributes.addFlashAttribute("successMessage",
                "Redis Cache manuel olarak temizlendi! Bu sayfa yüklenirken veriler MySQL'den (Cache MISS) çekildi. "
                + "Şimdi 'Sayfayı Yenile (Read Test)' butonuna basarak Redis Cache HIT hızını görebilirsiniz.");
        return "redirect:/";
    }

    /**
     * Hadoop HDFS'ten görsel/dosya okuma endpoint'i (Tarayıcıdaki <img> etiketleri buradan beslenir)
     */
    @GetMapping("/hdfs/file/{fileName:.+}")
    @ResponseBody
    public ResponseEntity<byte[]> serveFileFromHdfs(@PathVariable String fileName) throws IOException {
        byte[] data = hdfsService.readFileFromHdfs(fileName);
        MediaType contentType = MediaType.IMAGE_PNG;
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            contentType = MediaType.IMAGE_JPEG;
        } else if (lower.endsWith(".gif")) {
            contentType = MediaType.IMAGE_GIF;
        } else if (lower.endsWith(".pdf")) {
            contentType = MediaType.APPLICATION_PDF;
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName + "\"")
                .header("X-Storage-Backend", "Hadoop-HDFS (hdfs://localhost:9000/patent_app/images/" + fileName + ")")
                .contentType(contentType)
                .body(data);
    }

    /**
     * SAYFA 2: Ollama Local LLM (llama3.2:latest) Sohbet Sayfası
     */
    @GetMapping("/chat")
    public String chatPage(Model model) {
        model.addAttribute("ollamaModel", ollamaService.getOllamaModel());
        model.addAttribute("ollamaUrl", ollamaService.getOllamaBaseUrl());
        return "chat";
    }

    /**
     * AJAX Chat API: Tarayıcıdan gelen mesajı Ollama (HTTP 11434) sunucusuna iletir.
     */
    @PostMapping("/api/chat")
    @ResponseBody
    public Map<String, Object> chatApi(@RequestBody Map<String, String> payload) {
        String prompt = payload.getOrDefault("prompt", "");
        long start = System.currentTimeMillis();
        String answer = ollamaService.chatWithLlama(prompt);
        long durationMs = System.currentTimeMillis() - start;

        Map<String, Object> result = new HashMap<>();
        result.put("reply", answer);
        result.put("model", ollamaService.getOllamaModel());
        result.put("durationMs", durationMs);
        return result;
    }
}
