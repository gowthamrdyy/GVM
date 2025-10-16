#!/usr/bin/env python3
"""
GVM Virtual Mentor - Python Backend Service
Enhanced PDF processing and AI integration with web interface
"""

import os
import json
import logging
from flask import Flask, request, jsonify, render_template, redirect, url_for, flash
from werkzeug.utils import secure_filename
import PyPDF2
import google.generativeai as genai
from firebase_admin import credentials, initialize_app, firestore, storage
import firebase_admin
from datetime import datetime
import tempfile
import traceback

# Configure logging
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

# Initialize Flask app
app = Flask(__name__)
app.secret_key = 'your-secret-key-change-this'  # Change this in production

# Configuration
UPLOAD_FOLDER = 'uploads'
ALLOWED_EXTENSIONS = {'pdf'}
MAX_CONTENT_LENGTH = 16 * 1024 * 1024  # 16MB max file size

app.config['UPLOAD_FOLDER'] = UPLOAD_FOLDER
app.config['MAX_CONTENT_LENGTH'] = MAX_CONTENT_LENGTH

# Create upload directory if it doesn't exist
os.makedirs(UPLOAD_FOLDER, exist_ok=True)

# Initialize Firebase Admin SDK
def initialize_firebase():
    """Initialize Firebase Admin SDK"""
    try:
        # Use service account key file (you'll need to download this from Firebase Console)
        cred = credentials.Certificate('firebase-service-account.json')
        firebase_admin.initialize_app(cred, {
            'storageBucket': 'your-project-id.appspot.com'  # Replace with your project ID
        })
        logger.info("Firebase initialized successfully")
        return True
    except Exception as e:
        logger.error(f"Firebase initialization failed: {e}")
        return False

# Initialize Gemini AI
def initialize_gemini():
    """Initialize Gemini AI with API key"""
    try:
        # Replace with your actual Gemini API key
        api_key = os.getenv('GEMINI_API_KEY', 'YOUR_GEMINI_API_KEY')
        genai.configure(api_key=api_key)
        logger.info("Gemini AI initialized successfully")
        return True
    except Exception as e:
        logger.error(f"Gemini AI initialization failed: {e}")
        return False

# Initialize services
firebase_initialized = initialize_firebase()
gemini_initialized = initialize_gemini()

def allowed_file(filename):
    """Check if file extension is allowed"""
    return '.' in filename and filename.rsplit('.', 1)[1].lower() in ALLOWED_EXTENSIONS

def extract_text_from_pdf(file_path):
    """Extract text from PDF file using PyPDF2"""
    try:
        text = ""
        with open(file_path, 'rb') as file:
            pdf_reader = PyPDF2.PdfReader(file)
            
            # Limit to first 10 pages for performance
            max_pages = min(len(pdf_reader.pages), 10)
            
            for page_num in range(max_pages):
                page = pdf_reader.pages[page_num]
                text += page.extract_text() + "\n"
        
        return text.strip()
    except Exception as e:
        logger.error(f"Error extracting text from PDF: {e}")
        raise

def analyze_content_with_gemini(content):
    """Analyze content using Gemini AI"""
    try:
        model = genai.GenerativeModel('gemini-pro')
        
        prompt = f"""
        Analyze the following document content and provide a comprehensive summary including:
        
        1. **Key Concepts**: Main ideas and important topics
        2. **Learning Objectives**: What someone should learn from this content
        3. **Summary**: A clear, structured overview
        4. **Important Points**: Critical information to remember
        
        Format your response in a clear, structured manner with headers and bullet points.
        
        Content to analyze:
        {content}
        """
        
        response = model.generate_content(prompt)
        return response.text
    except Exception as e:
        logger.error(f"Error analyzing content with Gemini: {e}")
        raise

def generate_quiz_with_gemini(content):
    """Generate quiz questions using Gemini AI"""
    try:
        model = genai.GenerativeModel('gemini-pro')
        
        prompt = f"""
        Based on the following content, generate 5 multiple-choice questions to test understanding.
        
        Format your response as valid JSON with this exact structure:
        {{
            "questions": [
                {{
                    "question": "Question text here",
                    "options": ["Option A", "Option B", "Option C", "Option D"],
                    "correctAnswer": "Option A",
                    "explanation": "Explanation of why this answer is correct"
                }}
            ]
        }}
        
        Make sure the questions test different aspects of the content and are at an appropriate difficulty level.
        
        Content: {content}
        """
        
        response = model.generate_content(prompt)
        
        # Clean up the response to extract JSON
        response_text = response.text.strip()
        if response_text.startswith('```json'):
            response_text = response_text[7:]
        if response_text.endswith('```'):
            response_text = response_text[:-3]
        
        quiz_data = json.loads(response_text)
        return quiz_data
    except Exception as e:
        logger.error(f"Error generating quiz with Gemini: {e}")
        raise

def save_to_firestore(collection, data):
    """Save data to Firestore"""
    try:
        if not firebase_initialized:
            logger.warning("Firebase not initialized, skipping save")
            return None
            
        db = firestore.client()
        doc_ref = db.collection(collection).add(data)
        logger.info(f"Data saved to Firestore collection '{collection}'")
        return doc_ref[1].id
    except Exception as e:
        logger.error(f"Error saving to Firestore: {e}")
        return None

# Web Routes
@app.route('/')
def index():
    """Main page with upload form"""
    return render_template('index.html')

@app.route('/upload', methods=['POST'])
def upload_file():
    """Handle PDF file upload and processing"""
    try:
        if 'file' not in request.files:
            flash('No file selected')
            return redirect(request.url)
        
        file = request.files['file']
        if file.filename == '':
            flash('No file selected')
            return redirect(request.url)
        
        if file and allowed_file(file.filename):
            filename = secure_filename(file.filename)
            file_path = os.path.join(app.config['UPLOAD_FOLDER'], filename)
            file.save(file_path)
            
            # Extract text from PDF
            logger.info(f"Extracting text from {filename}")
            extracted_text = extract_text_from_pdf(file_path)
            
            if not extracted_text:
                flash('No text found in PDF. Please ensure the PDF contains selectable text.')
                return redirect(url_for('index'))
            
            # Analyze content with Gemini
            logger.info("Analyzing content with Gemini AI")
            analysis = analyze_content_with_gemini(extracted_text)
            
            # Generate quiz
            logger.info("Generating quiz questions")
            quiz_data = generate_quiz_with_gemini(extracted_text)
            
            # Save to Firestore
            analysis_data = {
                'filename': filename,
                'content': extracted_text[:1000] + '...' if len(extracted_text) > 1000 else extracted_text,
                'analysis': analysis,
                'timestamp': datetime.now(),
                'type': 'pdf_analysis'
            }
            save_to_firestore('analyses', analysis_data)
            
            # Clean up uploaded file
            os.remove(file_path)
            
            return render_template('results.html', 
                                 filename=filename,
                                 analysis=analysis,
                                 quiz=quiz_data)
        
        else:
            flash('Invalid file type. Please upload a PDF file.')
            return redirect(url_for('index'))
            
    except Exception as e:
        logger.error(f"Error processing upload: {e}")
        flash(f'Error processing file: {str(e)}')
        return redirect(url_for('index'))

@app.route('/roadmap', methods=['GET', 'POST'])
def roadmap():
    """Generate learning roadmap from text input"""
    if request.method == 'GET':
        return render_template('roadmap.html')
    
    try:
        learning_goals = request.form.get('learning_goals', '').strip()
        
        if not learning_goals:
            flash('Please enter your learning goals')
            return redirect(url_for('roadmap'))
        
        # Generate roadmap with Gemini
        model = genai.GenerativeModel('gemini-pro')
        prompt = f"""
        Create a detailed learning roadmap for the following goals: {learning_goals}
        
        Provide a structured roadmap with:
        1. **Prerequisites**: What knowledge/skills are needed to start
        2. **Learning Phases**: Break down into manageable phases with timelines
        3. **Key Topics**: Important subjects to cover in each phase
        4. **Resources**: Recommended books, courses, or materials
        5. **Milestones**: How to measure progress and achievements
        6. **Assessment**: Ways to test knowledge at each stage
        
        Format the response clearly with headers, bullet points, and estimated timeframes.
        """
        
        response = model.generate_content(prompt)
        roadmap_content = response.text
        
        # Save to Firestore
        roadmap_data = {
            'input': learning_goals,
            'roadmap': roadmap_content,
            'timestamp': datetime.now(),
            'type': 'learning_roadmap'
        }
        save_to_firestore('roadmaps', roadmap_data)
        
        return render_template('roadmap_result.html',
                             learning_goals=learning_goals,
                             roadmap=roadmap_content)
        
    except Exception as e:
        logger.error(f"Error generating roadmap: {e}")
        flash(f'Error generating roadmap: {str(e)}')
        return redirect(url_for('roadmap'))

@app.route('/quiz/<quiz_id>')
def take_quiz(quiz_id):
    """Display quiz for taking"""
    # This would fetch quiz from database in a real implementation
    return render_template('quiz.html', quiz_id=quiz_id)

# API Routes for Android app
@app.route('/api/analyze', methods=['POST'])
def api_analyze():
    """API endpoint for PDF analysis"""
    try:
        if 'file' not in request.files:
            return jsonify({'error': 'No file provided'}), 400
        
        file = request.files['file']
        if not allowed_file(file.filename):
            return jsonify({'error': 'Invalid file type'}), 400
        
        # Save temporary file
        with tempfile.NamedTemporaryFile(delete=False, suffix='.pdf') as tmp_file:
            file.save(tmp_file.name)
            
            # Extract and analyze
            text = extract_text_from_pdf(tmp_file.name)
            analysis = analyze_content_with_gemini(text)
            quiz = generate_quiz_with_gemini(text)
            
            # Clean up
            os.unlink(tmp_file.name)
            
            return jsonify({
                'success': True,
                'analysis': analysis,
                'quiz': quiz
            })
            
    except Exception as e:
        logger.error(f"API analysis error: {e}")
        return jsonify({'error': str(e)}), 500

@app.route('/api/roadmap', methods=['POST'])
def api_roadmap():
    """API endpoint for roadmap generation"""
    try:
        data = request.get_json()
        learning_goals = data.get('learning_goals', '')
        
        if not learning_goals:
            return jsonify({'error': 'Learning goals required'}), 400
        
        model = genai.GenerativeModel('gemini-pro')
        prompt = f"""Create a detailed learning roadmap for: {learning_goals}
        
        Include prerequisites, learning phases, key topics, resources, and milestones.
        Format clearly with headers and bullet points."""
        
        response = model.generate_content(prompt)
        
        return jsonify({
            'success': True,
            'roadmap': response.text
        })
        
    except Exception as e:
        logger.error(f"API roadmap error: {e}")
        return jsonify({'error': str(e)}), 500

@app.route('/health')
def health_check():
    """Health check endpoint"""
    return jsonify({
        'status': 'healthy',
        'firebase': firebase_initialized,
        'gemini': gemini_initialized,
        'timestamp': datetime.now().isoformat()
    })

if __name__ == '__main__':
    logger.info("Starting GVM Virtual Mentor Backend Service")
    logger.info(f"Firebase initialized: {firebase_initialized}")
    logger.info(f"Gemini AI initialized: {gemini_initialized}")
    
    # Run the app
    app.run(host='0.0.0.0', port=5000, debug=True)