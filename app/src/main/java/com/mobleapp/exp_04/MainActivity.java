package com.mobleapp.exp_04;

import android.content.ActivityNotFoundException;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Bundle;
import android.util.Size;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static final String STATE_PREVIEW_URI = "preview_uri";
    private static final String STATE_LOADING_URI = "loading_uri";
    private static final int MAX_PREVIEW_EDGE_PX = 2048;

    private final ExecutorService previewExecutor = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<PickVisualMediaRequest> photoPicker =
            registerForActivityResult(new PickVisualMedia(), uri -> {
                if (uri != null) {
                    loadPreview(uri);
                }
            });

    private ImageView imagePreview;
    private View emptyPreview;
    private Button pickImageButton;
    private Uri previewUri;
    private Uri loadingUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        int nightMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(nightMode != Configuration.UI_MODE_NIGHT_YES);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        imagePreview = findViewById(R.id.image_preview);
        emptyPreview = findViewById(R.id.empty_preview);
        pickImageButton = findViewById(R.id.pick_image_button);
        pickImageButton.setOnClickListener(view -> openPhotoPicker());

        if (savedInstanceState != null) {
            String savedPreview = savedInstanceState.getString(STATE_PREVIEW_URI);
            previewUri = savedPreview != null ? Uri.parse(savedPreview) : null;
            String savedPending = savedInstanceState.getString(STATE_LOADING_URI);
            Uri uriToRestore = savedPending != null ? Uri.parse(savedPending) : previewUri;
            if (uriToRestore != null) {
                loadPreview(uriToRestore);
            }
        }
    }

    private void openPhotoPicker() {
        PickVisualMediaRequest request = new PickVisualMediaRequest.Builder()
                .setMediaType(PickVisualMedia.ImageOnly.INSTANCE)
                .build();
        try {
            photoPicker.launch(request);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, R.string.photo_picker_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    private void loadPreview(Uri uri) {
        loadingUri = uri;
        pickImageButton.setEnabled(false);
        pickImageButton.setText(R.string.image_preview_loading);
        int previewEdge = Math.max(imagePreview.getWidth(), imagePreview.getHeight());
        int targetEdge = previewEdge == 0 ? MAX_PREVIEW_EDGE_PX
                : Math.min(previewEdge, MAX_PREVIEW_EDGE_PX);
        previewExecutor.execute(() -> {
            Bitmap bitmap = decodePreview(uri, targetEdge);
            runOnUiThread(() -> finishPreviewLoad(uri, bitmap));
        });
    }

    @Nullable
    private Bitmap decodePreview(Uri uri, int targetEdge) {
        try {
            ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), uri);
            return ImageDecoder.decodeBitmap(source, (decoder, info, unusedSource) -> {
                Size size = info.getSize();
                int longestEdge = Math.max(size.getWidth(), size.getHeight());
                if (longestEdge > targetEdge) {
                    double scale = (double) targetEdge / longestEdge;
                    int width = Math.max(1, (int) Math.round(size.getWidth() * scale));
                    int height = Math.max(1, (int) Math.round(size.getHeight() * scale));
                    decoder.setTargetSize(width, height);
                }
            });
        } catch (IOException | SecurityException exception) {
            return null;
        }
    }

    private void finishPreviewLoad(Uri uri, @Nullable Bitmap bitmap) {
        if (isDestroyed() || !uri.equals(loadingUri)) {
            return;
        }
        loadingUri = null;

        if (bitmap != null) {
            previewUri = uri;
            imagePreview.setImageBitmap(bitmap);
            imagePreview.setVisibility(View.VISIBLE);
            emptyPreview.setVisibility(View.GONE);
        } else {
            Toast.makeText(this, R.string.image_preview_error, Toast.LENGTH_SHORT).show();
            if (imagePreview.getDrawable() == null) {
                if (previewUri != null && !previewUri.equals(uri)) {
                    loadPreview(previewUri);
                    return;
                }
                previewUri = null;
            }
        }

        pickImageButton.setText(previewUri == null ? R.string.pick_image : R.string.pick_image_again);
        pickImageButton.setEnabled(true);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PREVIEW_URI, previewUri == null ? null : previewUri.toString());
        outState.putString(STATE_LOADING_URI, loadingUri == null ? null : loadingUri.toString());
    }

    @Override
    protected void onDestroy() {
        previewExecutor.shutdownNow();
        super.onDestroy();
    }
}
