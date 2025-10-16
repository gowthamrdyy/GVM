package com.gvm.virtualmentor.utils;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Log;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PdfUtils {

    private static final String TAG = "PdfUtils";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    public interface TextExtractionCallback {

        void onTextExtracted(String text);

        void onError(String error);
    }

    public static String getFileName(Context context, Uri uri) {
        String result = null;
        if (uri.getScheme().equals("content")) {
            try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameIndex >= 0) {
                        result = cursor.getString(nameIndex);
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error getting file name", e);
            }
        }
        if (result == null) {
            result = uri.getPath();
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        return result != null ? result : "Unknown file";
    }

    public static String getFileSize(Context context, Uri uri) {
        long size = 0;
        try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (sizeIndex >= 0) {
                    size = cursor.getLong(sizeIndex);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting file size", e);
        }

        return formatFileSize(size);
    }

    private static String formatFileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        String pre = "KMGTPE".charAt(exp - 1) + "";
        return String.format("%.1f %sB", bytes / Math.pow(1024, exp), pre);
    }

    public static void extractTextFromPdf(Context context, Uri pdfUri, TextExtractionCallback callback) {
        executor.execute(() -> {
            try {
                InputStream inputStream = context.getContentResolver().openInputStream(pdfUri);
                if (inputStream == null) {
                    callback.onError("Could not open PDF file");
                    return;
                }

                PdfReader reader = new PdfReader(inputStream);
                PdfDocument pdfDoc = new PdfDocument(reader);

                StringBuilder text = new StringBuilder();
                int numberOfPages = pdfDoc.getNumberOfPages();

                // Limit to first 10 pages to avoid overwhelming the AI
                int pagesToProcess = Math.min(numberOfPages, 10);

                for (int i = 1; i <= pagesToProcess; i++) {
                    String pageText = PdfTextExtractor.getTextFromPage(pdfDoc.getPage(i));
                    text.append(pageText).append("\n");
                }

                pdfDoc.close();
                inputStream.close();

                String extractedText = text.toString().trim();
                if (extractedText.isEmpty()) {
                    callback.onError("No text found in PDF");
                } else {
                    // Limit text length to avoid API limits
                    if (extractedText.length() > 10000) {
                        extractedText = extractedText.substring(0, 10000) + "...";
                    }
                    callback.onTextExtracted(extractedText);
                }

            } catch (Exception e) {
                Log.e(TAG, "Error extracting text from PDF", e);
                callback.onError("Failed to extract text: " + e.getMessage());
            }
        });
    }
}
