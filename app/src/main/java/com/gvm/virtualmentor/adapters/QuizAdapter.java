package com.gvm.virtualmentor.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.gvm.virtualmentor.R;
import com.gvm.virtualmentor.models.QuizQuestion;
import java.util.ArrayList;
import java.util.List;

public class QuizAdapter extends RecyclerView.Adapter<QuizAdapter.QuizViewHolder> {

    private final List<QuizQuestion> questions;

    public QuizAdapter(List<QuizQuestion> questions) {
        this.questions = questions;
    }

    @NonNull
    @Override
    public QuizViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_quiz_question, parent, false);
        return new QuizViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull QuizViewHolder holder, int position) {
        QuizQuestion question = questions.get(position);
        holder.bind(question, position + 1);
    }

    @Override
    public int getItemCount() {
        return questions.size();
    }

    public List<String> getUserAnswers() {
        List<String> answers = new ArrayList<>();
        for (QuizQuestion question : questions) {
            answers.add(question.getUserAnswer());
        }
        return answers;
    }

    static class QuizViewHolder extends RecyclerView.ViewHolder {
        private final TextView questionNumber;
        private final TextView questionText;
        private final RadioGroup optionsGroup;
        private final List<RadioButton> optionButtons;

        public QuizViewHolder(@NonNull View itemView) {
            super(itemView);
            questionNumber = itemView.findViewById(R.id.questionNumber);
            questionText = itemView.findViewById(R.id.questionText);
            optionsGroup = itemView.findViewById(R.id.optionsGroup);
            
            optionButtons = new ArrayList<>();
            optionButtons.add(itemView.findViewById(R.id.optionA));
            optionButtons.add(itemView.findViewById(R.id.optionB));
            optionButtons.add(itemView.findViewById(R.id.optionC));
            optionButtons.add(itemView.findViewById(R.id.optionD));
        }

        public void bind(QuizQuestion question, int number) {
            questionNumber.setText("Question " + number);
            questionText.setText(question.getQuestion());

            // Set up options
            List<String> options = question.getOptions();
            for (int i = 0; i < optionButtons.size() && i < options.size(); i++) {
                RadioButton button = optionButtons.get(i);
                button.setText(options.get(i));
                button.setVisibility(View.VISIBLE);
                
                // Clear previous selection
                button.setChecked(false);
                
                // Set up click listener
                final String optionText = options.get(i);
                button.setOnClickListener(v -> {
                    question.setUserAnswer(optionText);
                });
            }

            // Hide unused option buttons
            for (int i = options.size(); i < optionButtons.size(); i++) {
                optionButtons.get(i).setVisibility(View.GONE);
            }

            // Clear radio group selection
            optionsGroup.clearCheck();
        }
    }
}