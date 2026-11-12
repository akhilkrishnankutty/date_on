package com.example.dateon.Service;

import com.example.dateon.Dto.MatchRequestDTO;
import com.example.dateon.Dto.MatchResponseDTO;
import com.example.dateon.Dto.QuizAnswersDTO;
import com.example.dateon.Models.Users;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import java.util.List;

@Service
public class AIService {

    private static final Logger log = LoggerFactory.getLogger(AIService.class);

    private final RestTemplate restTemplate;

    @Value("${dateon.ai.service-url}")
    private String AI_service_URL;

    @Value("${dateon.ai.api-key}")
    private String aiSecretKey;

    public AIService() {
        this.restTemplate = new RestTemplate();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);
        this.restTemplate.setRequestFactory(factory);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void checkAiServiceConnectionOnStartup() {
        if (AI_service_URL == null || AI_service_URL.isBlank()) {
            log.warn("[AI Service] dateon.ai.service-url is not configured. Skipping startup connection check.");
            return;
        }

        String pingUrl = resolvePingUrl();
        try {
            HttpEntity<Void> entity = new HttpEntity<>(createAuthHeaders());
            ResponseEntity<String> response = restTemplate.exchange(
                    pingUrl,
                    HttpMethod.GET,
                    entity,
                    String.class
            );

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info(">>> Successfully connected to AI Service at {} (Response: {}) <<<", pingUrl, response.getBody());
                System.out.println(">>> [Dateon] Successfully connected to AI Service at: " + pingUrl + " <<<");
            } else {
                log.warn("[AI Service] Received non-200 status code: {} from {}", response.getStatusCode(), pingUrl);
            }
        } catch (Exception e) {
            log.warn("[AI Service] Could not connect to AI Service at {}: {}. Will retry during normal operations.", pingUrl, e.getMessage());
            System.err.println(">>> [Dateon] Warning: Could not connect to AI Service at " + pingUrl + " (" + e.getMessage() + ") <<<");
        }
    }

    private String resolvePingUrl() {
        if (AI_service_URL == null) return "";
        if (AI_service_URL.contains("/predict_compatibility")) {
            return AI_service_URL.replace("/predict_compatibility", "/ping");
        } else if (AI_service_URL.endsWith("/")) {
            return AI_service_URL + "ping";
        } else {
            return AI_service_URL + "/ping";
        }
    }

    private HttpHeaders createAuthHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (aiSecretKey != null && !aiSecretKey.isBlank()) {
            headers.set("X-Internal-Token", aiSecretKey);
        }
        return headers;
    }

    public double getCompatibilityScore(Users targetUser, List<Users> candidates) {
        if (candidates == null || candidates.isEmpty())
            return 0.0;

        try {
            MatchRequestDTO request = new MatchRequestDTO();
            request.setTarget_user(mapUserToQuizAnswers(targetUser));

            List<QuizAnswersDTO> candidateDTOs = candidates.stream()
                    .map(this::mapUserToQuizAnswers)
                    .toList();
            request.setCandidates(candidateDTOs);

            HttpEntity<MatchRequestDTO> entity = new HttpEntity<>(request, createAuthHeaders());
            ResponseEntity<MatchResponseDTO> response = restTemplate.exchange(
                    java.util.Objects.requireNonNull(AI_service_URL),
                    HttpMethod.POST,
                    entity,
                    MatchResponseDTO.class
            );

            if (response.getBody() != null && response.getBody().getResults() != null) {
                // Find max score in the batch results
                return response.getBody().getResults().stream()
                        .mapToDouble(r -> r.getCompatibility_score())
                        .max()
                        .orElse(0.0); // Keep 0-1 range
            }
        } catch (Exception e) {
            System.err.println("Error calling AI Service: " + e.getMessage());
            e.printStackTrace();
        }
        return 0.0; // Default fallback
    }

    public com.example.dateon.Dto.DetailedBreakdownResponseDTO getDetailedBreakdown(Users userA, Users userB) {
        if (userA == null || userB == null) return null;
        try {
            String breakdownUrl = AI_service_URL.replace("/predict_compatibility", "/predict_detailed_breakdown");
            com.example.dateon.Dto.PairRequestDTO request = new com.example.dateon.Dto.PairRequestDTO(
                    mapUserToQuizAnswers(userA),
                    mapUserToQuizAnswers(userB)
            );
            HttpEntity<com.example.dateon.Dto.PairRequestDTO> entity = new HttpEntity<>(request, createAuthHeaders());
            ResponseEntity<com.example.dateon.Dto.DetailedBreakdownResponseDTO> response = restTemplate.exchange(
                    breakdownUrl,
                    HttpMethod.POST,
                    entity,
                    com.example.dateon.Dto.DetailedBreakdownResponseDTO.class
            );
            return response.getBody();
        } catch (Exception e) {
            System.err.println("Error calling AI detailed breakdown: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    private QuizAnswersDTO mapUserToQuizAnswers(Users user) {
        QuizAnswersDTO dto = new QuizAnswersDTO();
        List<com.example.dateon.Models.Question> questions = user.getQuestions();

        if (questions == null || questions.isEmpty()) {
            System.err.println("User " + user.getId() + " has no questions answering stored.");
            return dto; // Return empty DTO to avoid null pointer in loop
        }

        for (com.example.dateon.Models.Question q : questions) {
            String text = q.getQuestionText().toLowerCase();
            String answer = q.getAnswerText();

            if (text.contains("second chances"))
                dto.setSecond_chances(answer);
            else if (text.contains("secret"))
                dto.setSecret_trust(answer);
            else if (text.contains("personal issues"))
                dto.setDiscuss_issues(answer);
            else if (text.contains("favorite time"))
                dto.setFav_time(answer);
            else if (text.contains("handle fear"))
                dto.setHandle_fear(answer);
            else if (text.contains("value most"))
                dto.setValue_friend(answer);
            else if (text.contains("affection"))
                dto.setExpress_affection(answer);
            else if (text.contains("logical"))
                dto.setLogical_emotional(answer);
            else if (text.contains("conflict"))
                dto.setHandle_conflict(answer);
            else if (text.contains("introvert"))
                dto.setIntrovert_extrovert(answer);
            else if (text.contains("lose interest"))
                dto.setLose_interest(answer);
            else if (text.contains("passionate"))
                dto.setPassionate_about(answer);
            // Handling the renamed/replaced questions
            else if (text.contains("movie genre") || text.contains("communication style"))
                dto.setCommunication_style(answer);
            else if (text.contains("cooking") || text.contains("de-stress"))
                dto.setDe_stress(answer);
            else if (text.contains("soulmates"))
                dto.setSoulmates(answer);
        }

        return dto;
    }
}
