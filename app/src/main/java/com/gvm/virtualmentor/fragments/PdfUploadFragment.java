package com.gvm.virtualmentor.fragments;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.Fragment;
import com.gvm.virtualmentor.R;
import com.gvm.virtualmentor.services.FirebaseService;
import com.gvm.virtualmentor.services.GeminiServiceSimple;
import com.gvm.virtualmentor.utils.PdfUtils;

public class PdfUploadFragment extends Fragment {

    private View rootView;
    private OnPdfAnalysisListener listener;
    private FirebaseService firebaseService;
    private GeminiServiceSimple geminiService;
    private Uri selectedPdfUri;

    public interface OnPdfAnalysisListener {
        void onPdfAnalysisStarted();
        void onPdfAnalysisCompleted(String analysis);
        void onPdfAnalysisError(String error);
    }

    private final ActivityResultLauncher<Intent> pdfPickerLauncher = 
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                selectedPdfUri = result.getData().getData();
                if (selectedPdfUri != null) {
                    displaySelectedFile(selectedPdfUri);
                }
            }
        });

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        if (context instanceof OnPdfAnalysisListener) {
            listener = (OnPdfAnalysisListener) context;
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_pdf_upload, container, false);
        return rootView;
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        firebaseService = new FirebaseService();
        geminiService = new GeminiServiceSimple();
        
        setupClickListeners();
    }

    private void setupClickListeners() {
        rootView.findViewById(R.id.uploadButton).setOnClickListener(v -> openPdfPicker());
        rootView.findViewById(R.id.analyzeButton).setOnClickListener(v -> analyzePdf());
    }

    private void openPdfPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("application/pdf");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        pdfPickerLauncher.launch(Intent.createChooser(intent, "Select PDF"));
    }

    private void displaySelectedFile(Uri uri) {
        String fileName = PdfUtils.getFileName(requireContext(), uri);
        String fileSize = PdfUtils.getFileSize(requireContext(), uri);
        
        TextView fileNameText = rootView.findViewById(R.id.fileNameText);
        TextView fileSizeText = rootView.findViewById(R.id.fileSizeText);
        View fileInfoLayout = rootView.findViewById(R.id.fileInfoLayout);
        View analyzeButton = rootView.findViewById(R.id.analyzeButton);
        
        fileNameText.setText(fileName);
        fileSizeText.setText(fileSize);
        fileInfoLayout.setVisibility(View.VISIBLE);
        analyzeButton.setVisibility(View.VISIBLE);
        
        // Animate the appearance
        fileInfoLayout.setAlpha(0f);
        analyzeButton.setAlpha(0f);
        
        fileInfoLayout.animate()
                .alpha(1f)
                .setDuration(300)
                .start();
                
        analyzeButton.animate()
                .alpha(1f)
                .setDuration(300)
                .setStartDelay(150)
                .start();
    }

    private void analyzePdf() {
        if (selectedPdfUri == null || listener == null) {
            return;
        }

        listener.onPdfAnalysisStarted();

        // Skip Firebase upload for now and go directly to text extraction
        extractAndAnalyzePdf();
    }

    private void extractAndAnalyzePdf() {
        // Extract text from PDF
        PdfUtils.extractTextFromPdf(requireContext(), selectedPdfUri, new PdfUtils.TextExtractionCallback() {
            @Override
            public void onTextExtracted(String text) {
                // Analyze the extracted text with Gemini
                geminiService.analyzePdfContent(text, new GeminiServiceSimple.AnalysisCallback() {
                    @Override
                    public void onAnalysisComplete(String analysis) {
                        // Skip Firebase save for now, just show results
                        if (listener != null) {
                            listener.onPdfAnalysisCompleted(analysis);
                        }
                    }

                    @Override
                    public void onError(String error) {
                        if (listener != null) {
                            listener.onPdfAnalysisError("Analysis failed: " + error);
                        }
                    }
                });
            }

            @Override
            public void onError(String error) {
                if (listener != null) {
                    listener.onPdfAnalysisError("Text extraction failed: " + error);
                }
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        rootView = null;
    }
}