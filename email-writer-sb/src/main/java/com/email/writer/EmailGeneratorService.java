
package com.email.writer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder; // Import the builder
import reactor.core.publisher.Mono;

import java.util.Map;

@Service
public class EmailGeneratorService {

    private final WebClient webClient;

    @Value("${gemini.api.url}")
    private String geminiApiUrl;

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    public EmailGeneratorService(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }

    public String generateEmailReply(EmailRequest emailRequest) {
        // Build Prompt
        String prompt = buildPrompt(emailRequest);
        // Craft a request body
        Map<String, Object> requestBody = Map.of(
                "contents", new Object[]{
                        Map.of("parts", new Object[]{
                                Map.of("text", prompt)
                        })
                }
        );

        // CORRECTED URI BUILDING: Build the full URI with query parameter first.
        String finalUrl = UriComponentsBuilder.fromUriString(geminiApiUrl)
                .queryParam("key", geminiApiKey)
                .toUriString();

        // Do request and get response
        String response = webClient.post()
                // Pass the completed URL string directly.
                .uri(finalUrl)
                .header("Content-Type", "application/json")
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(String.class)
                .block(); // .block() is simple but should be used with caution in reactive pipelines.

        // Extract response and return
        return extractResponseContent(response);
    }

    private String extractResponseContent(String response) {
        try {
            // Using ObjectMapper to parse the JSON response from the API
            ObjectMapper mapper = new ObjectMapper();
            JsonNode rootNode = mapper.readTree(response);

            // Navigating the JSON tree to get the generated text
            // The structure is based on the Gemini API response format
            return rootNode.path("candidates")
                    .get(0)
                    .path("content") // Note: The field is "content", not "contents" in the response
                    .path("parts")
                    .get(0)
                    .path("text")
                    .asText();
        } catch (Exception e) {
            // Log the error for debugging purposes
            // In a real application, you would use a proper logger like SLF4J
            System.err.println("Error processing response: " + response);
            e.printStackTrace();
            return "Error processing API response: " + e.getMessage();
        }
    }

    private String buildPrompt(EmailRequest emailRequest) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Generate a professional email reply for the following email content. Please do not generate a subject line. ");
        if (emailRequest.getTone() != null && !emailRequest.getTone().isEmpty()) {
            prompt.append("Use a ").append(emailRequest.getTone()).append(" tone.");
        }
        prompt.append("\n\nOriginal email:\n").append(emailRequest.getEmailContent());
        return prompt.toString();
    }
}