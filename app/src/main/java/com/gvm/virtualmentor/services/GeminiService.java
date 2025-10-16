package com.gvm.virtualmentor.services;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import com.gvm.virtualmentor.models.QuizQuestion;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class GeminiService {
    
    private static final String TAG = "GeminiService";
    private final Executor executor;
    private final Handler mainHandler;
    
    // Replace with your actual Gemini API key
    private static final String API_KEY = "YOUR_GEMINI_API_KEY";
    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-pro:generateContent";
    
    public GeminiService() {
        executor = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());
    }
    
    public interface AnalysisCallback {
        void onAnalysisComplete(String analysis);
        void onError(String error);
    }
    
    public interface RoadmapCallback {
        void onRoadmapGenerated(String roadmap);
        void onError(String error);
    }
    
    public interface QuizGenerationCallback {
        void onQuizGenerated(List<QuizQuestion> questions);
        void onError(String error);
    }
    
    private interface GeminiCallback {
        void onSuccess(String response);
        void onError(String error);
    }
    
    private void makeGeminiRequest(String prompt, GeminiCallback callback) {
        executor.execute(() -> {
            try {
                // Create JSON request body
                JSONObject requestBody = new JSONObject();
                JSONArray contents = new JSONArray();
                JSONObject content = new JSONObject();
                JSONArray parts = new JSONArray();
                JSONObject part = new JSONObject();
                
                part.put("text", prompt);
                parts.put(part);
                content.put("parts", parts);
                contents.put(content);
                requestBody.put("contents", contents);
                
                // Create HTTP connection
                URL url = new URL(BASE_URL + "?key=" + API_KEY);
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setDoOutput(true);
                connection.setConnectTimeout(30000);
                connection.setReadTimeout(30000);
                
                // Send request
                try (OutputStream os = connection.getOutputStream()) {
                    byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                }
                
                // Read response
                int responseCode = connection.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    StringBuilder response = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(
                            new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                        String responseLine;
                        while ((responseLine = br.readLine()) != null) {
                            response.append(responseLine.trim());
                        }
                    }
                    
                    // Parse response
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    JSONArray candidates = jsonResponse.getJSONArray("candidates");
                    if (candidates.length() > 0) {
                        JSONObject candidate = candidates.getJSONObject(0);
                        JSONObject contentObj = candidate.getJSONObject("content");
                        JSONArray partsArray = contentObj.getJSONArray("parts");
                        if (partsArray.length() > 0) {
                            String text = partsArray.getJSONObject(0).getString("text");
                            callback.onSuccess(text);
                        } else {
                            callback.onError("No content in response");
                        }
                    } else {
                        callback.onError("No candidates in response");
                    }
                } else {
                    callback.onError("Request failed with code: " + responseCode);
                }
                
            } catch (Exception e) {
                Log.e(TAG, "Request failed", e);
                callback.onError("Request failed: " + e.getMessage());
            }
        });
    }
    
    public void analyzePdfContent(String pdfContent, AnalysisCallback callback) {
        String prompt = "Analyze the following document content and provide a comprehensive summary " +
                "including key concepts, main topics, and learning objectives. Format the response " +
                "in a clear, structured manner:\n\n" + pdfContent;
        
        makeGeminiRequest(prompt, new GeminiCallback() {
            @Override
            public void onSuccess(String response) {
                mainHandler.post(() -> callback.onAnalysisComplete(response));
            }
            
            @Override
            public void onError(String error) {
                mainHandler.post(() -> callback.onError(error));
            }
        });
    }
    
    public void generateRoadmap(String learningGoals, RoadmapCallback callback) {
        String prompt = "Create a detailed learning roadmap for the following goals: " + learningGoals + 
                "\n\nProvide a structured roadmap with:\n" +
                "1. Prerequisites\n" +
                "2. Learning phases with timelines\n" +
                "3. Key topics and subtopics\n" +
                "4. Recommended resources\n" +
                "5. Milestones and assessments\n" +
                "Format the response clearly with headers and bullet points.";
        
        makeGeminiRequest(prompt, new GeminiCallback() {
            @Override
            public void onSuccess(String response) {
                mainHandler.post(() -> callback.onRoadmapGenerated(response));
            }
            
            @Override
            public void onError(String error) {
                mainHandler.post(() -> callback.onError(error));
            }
        });
    }
    
    public void generateQuiz(String content, QuizGenerationCallback callback) {
        String prompt = "Based on the following content, generate 5 multiple-choice questions " +
                "to test understanding. Format the response as JSON with this structure:\n" +
                "{\n" +
                "  \"questions\": [\n" +
                "    {\n" +
                "      \"question\": \"Question text\",\n" +
                "      \"options\": [\"A\", \"B\", \"C\", \"D\"],\n" +
                "      \"correctAnswer\": \"A\",\n" +
                "      \"explanation\": \"Why this is correct\"\n" +
                "    }\n" +
                "  ]\n" +
                "}\n\n" +
                "Content: " + content;
        
        makeGeminiRequest(prompt, new GeminiCallback() {
            @Override
            public void onSuccess(String response) {
                try {
                    List<QuizQuestion> questions = parseQuizJson(response);
                    mainHandler.post(() -> callback.onQuizGenerated(questions));
                } catch (Exception e) {
                    mainHandler.post(() -> callback.onError("Failed to parse quiz questions: " + e.getMessage()));
                }
            }
            
            @Override
            public void onError(String error) {
                mainHandler.post(() -> callback.onError(error));
            }
        });
    }
    
    private List<QuizQuestion> parseQuizJson(String jsonResponse) throws Exception {
        List<QuizQuestion> questions = new ArrayList<>();
        
        // Clean up the response to extract JSON
        String cleanJson = jsonResponse.trim();
        if (cleanJson.startsWith("```json")) {
            cleanJson = cleanJson.substring(7);
        }
        if (cleanJson.endsWith("```")) {
            cleanJson = cleanJson.substring(0, cleanJson.length() - 3);
        }
        
        JSONObject jsonObject = new JSONObject(cleanJson);
        JSONArray questionsArray = jsonObject.getJSONArray("questions");
        
        for (int i = 0; i < questionsArray.length(); i++) {
            JSONObject questionObj = questionsArray.getJSONObject(i);
            
            String questionText = questionObj.getString("question");
            JSONArray optionsArray = questionObj.getJSONArray("options");
            String correctAnswer = questionObj.getString("correctAnswer");
            String explanation = questionObj.optString("explanation", "");
            
            List<String> options = new ArrayList<>();
            for (int j = 0; j < optionsArray.length(); j++) {
                options.add(optionsArray.getString(j));
            }
            
            QuizQuestion question = new QuizQuestion(questionText, options, correctAnswer, explanation);
            questions.add(question);
        }
        
        return questions;
    }
}