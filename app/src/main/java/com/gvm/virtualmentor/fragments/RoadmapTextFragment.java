package com.gvm.virtualmentor.fragments;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import com.gvm.virtualmentor.R;
import com.gvm.virtualmentor.services.FirebaseService;
import com.gvm.virtualmentor.services.GeminiServiceSimple;

public class RoadmapTextFragment extends Fragment {

    private View rootView;
    private OnRoadmapGenerationListener listener;
    private FirebaseService firebaseService;
    private GeminiServiceSimple geminiService;
    
    private static final int MAX_CHARACTERS = 1000;

    public interface OnRoadmapGenerationListener {
        void onRoadmapGenerationStarted();
        void onRoadmapGenerated(String roadmap);
        void onRoadmapGenerationError(String error);
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        if (context instanceof OnRoadmapGenerationListener) {
            listener = (OnRoadmapGenerationListener) context;
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_roadmap_text, container, false);
        return rootView;
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        firebaseService = new FirebaseService();
        geminiService = new GeminiServiceSimple();
        
        setupTextWatcher();
        setupClickListeners();
    }

    private void setupTextWatcher() {
        android.widget.EditText roadmapEditText = rootView.findViewById(R.id.roadmapEditText);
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

    private void setupClickListeners() {
        android.widget.Button generateButton = rootView.findViewById(R.id.generateRoadmapButton);
        generateButton.setOnClickListener(v -> generateRoadmap());
        
        // Add a test button for immediate testing
        generateButton.setOnLongClickListener(v -> {
            // Long press to generate a test roadmap immediately
            android.widget.EditText editText = rootView.findViewById(R.id.roadmapEditText);
            editText.setText("Learn Android development from beginner to advanced level");
            generateRoadmap();
            return true;
        });
    }

    private void updateCharacterCounter(int currentLength) {
        String counterText = currentLength + " / " + MAX_CHARACTERS + " characters";
        TextView characterCounter = rootView.findViewById(R.id.characterCounter);
        characterCounter.setText(counterText);
        
        // Change color based on character count
        if (currentLength > MAX_CHARACTERS * 0.9) {
            characterCounter.setTextColor(getResources().getColor(R.color.error_red, null));
        } else if (currentLength > MAX_CHARACTERS * 0.7) {
            characterCounter.setTextColor(getResources().getColor(R.color.warning_orange, null));
        } else {
            characterCounter.setTextColor(getResources().getColor(R.color.text_secondary, null));
        }
    }

    private void updateGenerateButtonState(int currentLength) {
        boolean isEnabled = currentLength >= 10 && currentLength <= MAX_CHARACTERS;
        android.widget.Button generateButton = rootView.findViewById(R.id.generateRoadmapButton);
        generateButton.setEnabled(isEnabled);
        
        // Animate button state change
        float alpha = isEnabled ? 1.0f : 0.5f;
        generateButton.animate()
                .alpha(alpha)
                .setDuration(200)
                .start();
    }

    private void generateRoadmap() {
        android.widget.EditText roadmapEditText = rootView.findViewById(R.id.roadmapEditText);
        String inputText = roadmapEditText.getText().toString().trim();
        
        if (inputText.isEmpty() || listener == null) {
            return;
        }

        listener.onRoadmapGenerationStarted();

        geminiService.generateRoadmap(inputText, new GeminiServiceSimple.RoadmapCallback() {
            @Override
            public void onRoadmapGenerated(String roadmap) {
                // Skip Firebase save for now, just show results
                if (listener != null) {
                    listener.onRoadmapGenerated(roadmap);
                }
            }

            @Override
            public void onError(String error) {
                if (listener != null) {
                    listener.onRoadmapGenerationError(error);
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