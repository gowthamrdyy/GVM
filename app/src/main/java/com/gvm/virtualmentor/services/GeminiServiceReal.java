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

/**
 * Real Gemini AI Service - Replace YOUR_GEMINI_API_KEY with your actual API key
 */
public class GeminiServiceReal {

    private static final String TAG = "GeminiServiceReal";
    private final Executor executor;
    private final Handler mainHandler;

    // 🔑 Your Gemini API key
    private static final String API_KEY = "AIzaSyCpV0XJQ7nUv5y0uS5bRYWC_d7VDTSz5YI";

    // 🤖 Using Gemini 2.5 Flash model (latest and fastest)
    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent";

    public GeminiServiceReal() {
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
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    // Check if API key is set
                    if (API_KEY == null || API_KEY.isEmpty() || "YOUR_GEMINI_API_KEY".equals(API_KEY)) {
                        callback.onError("Please set your Gemini API key in GeminiServiceReal.java");
                        return;
                    }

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
                    connection.setConnectTimeout(60000); // 60 seconds
                    connection.setReadTimeout(120000); // 2 minutes for AI processing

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
                                return;
                            } else {
                                callback.onError("No content in response");
                                return;
                            }
                        } else {
                            callback.onError("No candidates in response");
                            return;
                        }
                    } else {
                        // Read error response
                        StringBuilder errorResponse = new StringBuilder();
                        try (BufferedReader br = new BufferedReader(
                                new InputStreamReader(connection.getErrorStream(), StandardCharsets.UTF_8))) {
                            String responseLine;
                            while ((responseLine = br.readLine()) != null) {
                                errorResponse.append(responseLine.trim());
                            }
                        }
                        Log.e(TAG, "API Error: " + responseCode + " - " + errorResponse.toString());
                        callback.onError("API Error " + responseCode + ": " + errorResponse.toString());
                    }

                } catch (Exception e) {
                    Log.e(TAG, "Request failed", e);
                    callback.onError("Request failed: " + e.getMessage());
                }
            }
        });
    }

    public void analyzePdfContent(String pdfContent, AnalysisCallback callback) {
        // Limit content length to avoid timeouts
        String limitedContent = pdfContent.length() > 2000
                ? pdfContent.substring(0, 2000) + "..." : pdfContent;

        String prompt = "Analyze this document briefly:\n"
                + "• Key concepts\n• Main topics\n• Learning objectives\n\n"
                + "Content: " + limitedContent;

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
        String prompt = "Create a concise learning roadmap for: " + learningGoals
                + "\n\nInclude:\n• Prerequisites\n• 3-4 Learning phases\n• Key topics\n• Resources\n• Milestones";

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
        String prompt = "Based on the following content, generate 5 multiple-choice questions "
                + "to test understanding. Format the response as valid JSON with this exact structure:\n"
                + "{\n"
                + "  \"questions\": [\n"
                + "    {\n"
                + "      \"question\": \"Question text here\",\n"
                + "      \"options\": [\"Option A\", \"Option B\", \"Option C\", \"Option D\"],\n"
                + "      \"correctAnswer\": \"Option A\",\n"
                + "      \"explanation\": \"Why this answer is correct\"\n"
                + "    }\n"
                + "  ]\n"
                + "}\n\n"
                + "Make sure the questions test different aspects of the content and are at an appropriate difficulty level.\n\n"
                + "Content: " + content;

        makeGeminiRequest(prompt, new GeminiCallback() {
            @Override
            public void onSuccess(String response) {
                try {
                    List<QuizQuestion> questions = parseQuizJson(response);
                    mainHandler.post(() -> callback.onQuizGenerated(questions));
                } catch (Exception e) {
                    Log.e(TAG, "Failed to parse quiz JSON", e);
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

        // Find JSON object in response
        int jsonStart = cleanJson.indexOf("{");
        int jsonEnd = cleanJson.lastIndexOf("}") + 1;
        if (jsonStart >= 0 && jsonEnd > jsonStart) {
            cleanJson = cleanJson.substring(jsonStart, jsonEnd);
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
