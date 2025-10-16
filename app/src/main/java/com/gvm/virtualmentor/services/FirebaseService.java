package com.gvm.virtualmentor.services;

import android.net.Uri;
import android.util.Log;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class FirebaseService {
    
    private static final String TAG = "FirebaseService";
    private final FirebaseFirestore firestore;
    private final FirebaseStorage storage;
    
    public FirebaseService() {
        firestore = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();
        Log.d(TAG, "FirebaseService initialized");
    }
    
    public interface FileUploadCallback {
        void onSuccess(String downloadUrl);
        void onFailure(String error);
        void onProgress(int progress);
    }
    
    public interface DataSaveCallback {
        void onSuccess();
        void onFailure(String error);
    }
    
    public void uploadPdfFile(Uri fileUri, FileUploadCallback callback) {
        String fileName = "pdfs/" + UUID.randomUUID().toString() + ".pdf";
        StorageReference fileRef = storage.getReference().child(fileName);
        
        fileRef.putFile(fileUri)
                .addOnProgressListener(taskSnapshot -> {
                    int progress = (int) ((100.0 * taskSnapshot.getBytesTransferred()) / taskSnapshot.getTotalByteCount());
                    callback.onProgress(progress);
                })
                .addOnSuccessListener(taskSnapshot -> {
                    fileRef.getDownloadUrl().addOnSuccessListener(uri -> {
                        callback.onSuccess(uri.toString());
                    }).addOnFailureListener(e -> {
                        callback.onFailure("Failed to get download URL: " + e.getMessage());
                    });
                })
                .addOnFailureListener(e -> {
                    callback.onFailure("Upload failed: " + e.getMessage());
                });
    }
    
    public void saveAnalysisResults(String content, String analysis, DataSaveCallback callback) {
        Map<String, Object> data = new HashMap<>();
        data.put("content", content);
        data.put("analysis", analysis);
        data.put("timestamp", System.currentTimeMillis());
        data.put("type", "analysis");
        
        firestore.collection("analyses")
                .add(data)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Analysis saved with ID: " + documentReference.getId());
                    callback.onSuccess();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error saving analysis", e);
                    callback.onFailure("Failed to save analysis: " + e.getMessage());
                });
    }
    
    public void saveRoadmap(String input, String roadmap, DataSaveCallback callback) {
        Map<String, Object> data = new HashMap<>();
        data.put("input", input);
        data.put("roadmap", roadmap);
        data.put("timestamp", System.currentTimeMillis());
        data.put("type", "roadmap");
        
        firestore.collection("roadmaps")
                .add(data)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Roadmap saved with ID: " + documentReference.getId());
                    callback.onSuccess();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error saving roadmap", e);
                    callback.onFailure("Failed to save roadmap: " + e.getMessage());
                });
    }
    
    public void saveQuizResults(int score, int totalQuestions, String report) {
        Map<String, Object> data = new HashMap<>();
        data.put("score", score);
        data.put("totalQuestions", totalQuestions);
        data.put("percentage", (double) score / totalQuestions * 100);
        data.put("report", report);
        data.put("timestamp", System.currentTimeMillis());
        
        firestore.collection("quiz_results")
                .add(data)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Quiz results saved with ID: " + documentReference.getId());
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error saving quiz results", e);
                });
    }
}