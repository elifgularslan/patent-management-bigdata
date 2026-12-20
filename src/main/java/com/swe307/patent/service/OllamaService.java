package com.swe307.patent.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Service
public class OllamaService {

    @Value("${ollama.base-url:http://localhost:11434}")
    private String ollamaBaseUrl;

    @Value("${ollama.model:llama3.2:latest}")
    private String ollamaModel;

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * Yerel Ollama sunucusuna (HTTP 11434) mesaj gönderir ve llama3.2:latest modelinden yanıt alır.
     */
    @SuppressWarnings("unchecked")
    public String chatWithLlama(String prompt) {
        String url = ollamaBaseUrl + "/api/generate";

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", ollamaModel);
        requestBody.put("prompt", prompt);
        requestBody.put("stream", false);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);
            if (response.getBody() != null && response.getBody().containsKey("response")) {
                return String.valueOf(response.getBody().get("response"));
            }
            return "Ollama sunucusundan boş yanıt döndü.";
        } catch (Exception e) {
            return "HATA: Yerel Ollama sunucusuna (" + ollamaBaseUrl + " - Model: " + ollamaModel + ") bağlanılamadı. "
                    + "Lütfen terminalde 'ollama serve' ve 'ollama pull llama3.2:latest' komutlarının çalıştığından emin olun.\nDetay: "
                    + e.getMessage();
        }
    }

    public String getOllamaModel() {
        return ollamaModel;
    }

    public String getOllamaBaseUrl() {
        return ollamaBaseUrl;
    }
}
