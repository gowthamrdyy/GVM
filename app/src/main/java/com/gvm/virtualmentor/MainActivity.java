package com.gvm.virtualmentor;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.gvm.virtualmentor.services.GeminiServiceReal;
import com.gvm.virtualmentor.models.QuizQuestion;
import java.util.List;
import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {

    // UI Components
    private LinearLayout mainOptionsLayout;
    private LinearLayout pdfUploadSection;
    private LinearLayout roadmapInputSection;
    private LinearLayout resultsSection;
    private LinearLayout quizSection;
    private LinearLayout performanceSection;
    
    // PDF Upload Components
    private Button selectPdfButton;
    private Button analyzePdfButton;
    private TextView selectedFileName;
    
    // Roadmap Components
    private EditText roadmapEditText;
    private TextView characterCounter;
    private Button generateRoadmapButton;
    
    // Results Components
    private TextView resultsTitle;
    private TextView resultsText;
    
    // Quiz Components
    private LinearLayout quizContainer;
    private Button submitQuizButton;
    private TextView performanceReport;
    
    // Services
    private GeminiServiceReal geminiService;
    
    // Data
    private Uri selectedPdfUri;
    private List<QuizQuestion> currentQuiz;
    private static final int MAX_CHARACTERS = 1000;

    // File picker launcher
    private final ActivityResultLauncher<Intent> pdfPickerLauncher = 
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                selectedPdfUri = result.getData().getData();
                if (selectedPdfUri != null) {
                    displaySelectedFile();
                }
            }
        });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initializeViews();
        initializeServices();
        setupClickListeners();
    }

    private void initializeViews() {
        // Main sections
        mainOptionsLayout = findViewById(R.id.mainOptionsLayout);
        pdfUploadSection = findViewById(R.id.pdfUploadSection);
        roadmapInputSection = findViewById(R.id.roadmapInputSection);
        resultsSection = findViewById(R.id.resultsSection);
        quizSection = findViewById(R.id.quizSection);
        performanceSection = findViewById(R.id.performanceSection);
        
        // PDF upload components
        selectPdfButton = findViewById(R.id.selectPdfButton);
        analyzePdfButton = findViewById(R.id.analyzePdfButton);
        selectedFileName = findViewById(R.id.selectedFileName);
        
        // Roadmap components
        roadmapEditText = findViewById(R.id.roadmapEditText);
        characterCounter = findViewById(R.id.characterCounter);
        generateRoadmapButton = findViewById(R.id.generateRoadmapButton);
        
        // Results components
        resultsTitle = findViewById(R.id.resultsTitle);
        resultsText = findViewById(R.id.resultsText);
        
        // Quiz components
        quizContainer = findViewById(R.id.quizContainer);
        submitQuizButton = findViewById(R.id.submitQuizButton);
        performanceReport = findViewById(R.id.performanceReport);
    }

    private void initializeServices() {
        geminiService = new GeminiServiceReal();
        currentQuiz = new ArrayList<>();
    }

    private void setupClickListeners() {
        // Main option cards
        findViewById(R.id.pdfAnalysisCard).setOnClickListener(v -> showPdfUploadSection());
        findViewById(R.id.roadmapCard).setOnClickListener(v -> showRoadmapInputSection());
        
        // Back buttons
        findViewById(R.id.backToPdfOptionsButton).setOnClickListener(v -> showMainOptions());
        findViewById(R.id.backToRoadmapOptionsButton).setOnClickListener(v -> showMainOptions());
        
        // PDF upload buttons
        selectPdfButton.setOnClickListener(v -> openPdfPicker());
        analyzePdfButton.setOnClickListener(v -> analyzePdf());
        
        // Roadmap buttons
        generateRoadmapButton.setOnClickListener(v -> generateRoadmap());
        
        // Quiz button
        submitQuizButton.setOnClickListener(v -> submitQuiz());
        
        // Text watcher for roadmap input
        setupRoadmapTextWatcher();
    }

    private void setupRoadmapTextWatcher() {
        roadmapEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateCharacterCounter(s.length());
                updateGenerateButtonState(s.length());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void updateCharacterCounter(int currentLength) {
        String counterText = currentLength + " / " + MAX_CHARACTERS + " characters";
        characterCounter.setText(counterText);
    }

    private void updateGenerateButtonState(int currentLength) {
        boolean isEnabled = currentLength >= 10 && currentLength <= MAX_CHARACTERS;
        generateRoadmapButton.setEnabled(isEnabled);
    }

    // Navigation methods
    private void showMainOptions() {
        mainOptionsLayout.setVisibility(View.VISIBLE);
        pdfUploadSection.setVisibility(View.GONE);
        roadmapInputSection.setVisibility(View.GONE);
        hideResultsSections();
    }

    private void showPdfUploadSection() {
        mainOptionsLayout.setVisibility(View.GONE);
        pdfUploadSection.setVisibility(View.VISIBLE);
        roadmapInputSection.setVisibility(View.GONE);
        hideResultsSections();
    }

    private void showRoadmapInputSection() {
        mainOptionsLayout.setVisibility(View.GONE);
        pdfUploadSection.setVisibility(View.GONE);
        roadmapInputSection.setVisibility(View.VISIBLE);
        hideResultsSections();
    }

    private void hideResultsSections() {
        resultsSection.setVisibility(View.GONE);
        quizSection.setVisibility(View.GONE);
        performanceSection.setVisibility(View.GONE);
    }

    // PDF handling methods
    private void openPdfPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("application/pdf");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        pdfPickerLauncher.launch(Intent.createChooser(intent, "Select PDF"));
    }

    private void displaySelectedFile() {
        String fileName = getFileName(selectedPdfUri);
        selectedFileName.setText("Selected: " + fileName);
        selectedFileName.setVisibility(View.VISIBLE);
        analyzePdfButton.setVisibility(View.VISIBLE);
    }

    private String getFileName(Uri uri) {
        String path = uri.getPath();
        if (path != null) {
            int cut = path.lastIndexOf('/');
            if (cut != -1) {
                return path.substring(cut + 1);
            }
        }
        return "document.pdf";
    }

    private void analyzePdf() {
        if (selectedPdfUri == null) return;
        
        // Show loading
        resultsTitle.setText("📄 Analyzing PDF...");
        resultsText.setText("Please wait while we analyze your document...");
        resultsSection.setVisibility(View.VISIBLE);
        
        // Extract real PDF content using PdfUtils
        com.gvm.virtualmentor.utils.PdfUtils.extractTextFromPdf(this, selectedPdfUri, new com.gvm.virtualmentor.utils.PdfUtils.TextExtractionCallback() {
            @Override
            public void onTextExtracted(String pdfContent) {
                // Analyze real PDF content with Gemini AI
                geminiService.analyzePdfContent(pdfContent, new GeminiServiceReal.AnalysisCallback() {
                    @Override
                    public void onAnalysisComplete(String analysis) {
                        runOnUiThread(() -> {
                            resultsTitle.setText("📄 PDF Analysis Results");
                            resultsText.setText(analysis);
                            generateQuizFromContent(analysis);
                        });
                    }

                    @Override
                    public void onError(String error) {
                        runOnUiThread(() -> {
                            resultsTitle.setText("❌ Analysis Error");
                            resultsText.setText("Error: " + error);
                        });
                    }
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    resultsTitle.setText("❌ PDF Error");
                    resultsText.setText("Could not extract text from PDF: " + error);
                });
            }
        });
    }

    // Roadmap handling methods
    private void generateRoadmap() {
        String inputText = roadmapEditText.getText().toString().trim();
        if (inputText.isEmpty()) return;
        
        // Show loading
        resultsTitle.setText("🗺️ Generating Roadmap...");
        resultsText.setText("Please wait while we create your personalized learning roadmap...");
        resultsSection.setVisibility(View.VISIBLE);
        
        geminiService.generateRoadmap(inputText, new GeminiServiceReal.RoadmapCallback() {
            @Override
            public void onRoadmapGenerated(String roadmap) {
                runOnUiThread(() -> {
                    resultsTitle.setText("🗺️ Your Learning Roadmap");
                    resultsText.setText(roadmap);
                });
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> {
                    resultsTitle.setText("❌ Roadmap Error");
                    resultsText.setText("Error: " + error);
                });
            }
        });
    }

    // Quiz handling methods
    private void generateQuizFromContent(String content) {
        geminiService.generateQuiz(content, new GeminiServiceReal.QuizGenerationCallback() {
            @Override
            public void onQuizGenerated(List<QuizQuestion> questions) {
                runOnUiThread(() -> {
                    currentQuiz.clear();
                    currentQuiz.addAll(questions);
                    displayQuiz();
                });
            }

            @Override
            public void onError(String error) {
                // Quiz generation failed, but analysis succeeded
                // This is optional, so we don't show error
            }
        });
    }

    private void displayQuiz() {
        quizContainer.removeAllViews();
        
        for (int i = 0; i < currentQuiz.size(); i++) {
            QuizQuestion question = currentQuiz.get(i);
            addQuestionToContainer(question, i);
        }
        
        quizSection.setVisibility(View.VISIBLE);
    }

    private void addQuestionToContainer(QuizQuestion question, int index) {
        // Create question layout
        LinearLayout questionLayout = new LinearLayout(this);
        questionLayout.setOrientation(LinearLayout.VERTICAL);
        questionLayout.setPadding(0, 0, 0, 32);
        
        // Question text
        TextView questionText = new TextView(this);
        questionText.setText((index + 1) + ". " + question.getQuestion());
        questionText.setTextColor(0xFFFFFFFF);
        questionText.setTextSize(16);
        questionText.setPadding(0, 0, 0, 16);
        questionLayout.addView(questionText);
        
        // Radio group for options
        RadioGroup radioGroup = new RadioGroup(this);
        radioGroup.setTag(index); // Store question index
        
        for (int i = 0; i < question.getOptions().size(); i++) {
            RadioButton radioButton = new RadioButton(this);
            radioButton.setText(question.getOptions().get(i));
            radioButton.setTextColor(0xFFFFFFFF);
            radioButton.setTag(question.getOptions().get(i)); // Store option text
            radioGroup.addView(radioButton);
        }
        
        questionLayout.addView(radioGroup);
        quizContainer.addView(questionLayout);
    }

    private void submitQuiz() {
        List<String> userAnswers = new ArrayList<>();
        
        // Collect answers from radio groups
        for (int i = 0; i < quizContainer.getChildCount(); i++) {
            LinearLayout questionLayout = (LinearLayout) quizContainer.getChildAt(i);
            RadioGroup radioGroup = (RadioGroup) questionLayout.getChildAt(1);
            
            int selectedId = radioGroup.getCheckedRadioButtonId();
            if (selectedId != -1) {
                RadioButton selectedButton = findViewById(selectedId);
                userAnswers.add((String) selectedButton.getTag());
            } else {
                userAnswers.add(""); // No answer selected
            }
        }
        
        // Calculate score
        int score = calculateScore(userAnswers);
        String report = generatePerformanceReport(score, currentQuiz.size());
        
        // Show performance report
        performanceReport.setText(report);
        performanceSection.setVisibility(View.VISIBLE);
    }

    private int calculateScore(List<String> userAnswers) {
        int correct = 0;
        for (int i = 0; i < Math.min(userAnswers.size(), currentQuiz.size()); i++) {
            if (userAnswers.get(i).equals(currentQuiz.get(i).getCorrectAnswer())) {
                correct++;
            }
        }
        return correct;
    }

    private String generatePerformanceReport(int score, int total) {
        double percentage = (double) score / total * 100;
        
        StringBuilder report = new StringBuilder();
        report.append("Quiz Results\n\n");
        report.append("Score: ").append(score).append("/").append(total).append("\n");
        report.append("Percentage: ").append(String.format("%.1f", percentage)).append("%\n\n");
        
        if (percentage >= 80) {
            report.append("🎉 Excellent! You have a strong understanding of the material.");
        } else if (percentage >= 60) {
            report.append("👍 Good job! Consider reviewing some concepts for better mastery.");
        } else {
            report.append("📚 Keep studying! Focus on the areas where you missed questions.");
        }
        
        return report.toString();
    }

}