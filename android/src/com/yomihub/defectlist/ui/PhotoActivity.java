package com.yomihub.defectlist.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.yomihub.defectlist.R;

import java.io.File;

/**
 * Full-screen dark photo viewer with pinch-to-zoom, pan, and double-tap zoom.
 */
public class PhotoActivity extends Activity {
    public static final String EXTRA_PHOTO_PATH = "photo_path";
    public static final String EXTRA_PHOTO_LABEL = "photo_label";
    public static final String EXTRA_PHOTO_DATE = "photo_date";

    private ZoomImageView imageView;
    private ProgressBar progressBar;
    private TextView errorView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String path = getIntent().getStringExtra(EXTRA_PHOTO_PATH);
        String label = getIntent().getStringExtra(EXTRA_PHOTO_LABEL);
        String date = getIntent().getStringExtra(EXTRA_PHOTO_DATE);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(UiHelper.COLOR_PHOTO_BG);

        // Main zoomable image
        imageView = new ZoomImageView(this);
        root.addView(imageView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        progressBar = new ProgressBar(this);
        FrameLayout.LayoutParams pbLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(progressBar, pbLp);

        errorView = new TextView(this);
        errorView.setTextColor(Color.parseColor("#DDE8EB"));
        errorView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        errorView.setGravity(Gravity.CENTER);
        errorView.setPadding(UiHelper.dp(this, 24), UiHelper.dp(this, 24), UiHelper.dp(this, 24), UiHelper.dp(this, 24));
        errorView.setVisibility(View.GONE);
        root.addView(errorView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // Top overlay bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(Color.parseColor("#B0102630"));
        topBar.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 12), UiHelper.dp(this, 12), UiHelper.dp(this, 12));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView labelTv = new TextView(this);
        labelTv.setText(label != null && !label.isEmpty() ? label : "Ảnh lỗi");
        labelTv.setTextColor(Color.WHITE);
        labelTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        labelTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(labelTv);

        if (date != null && !date.isEmpty()) {
            TextView dateTv = new TextView(this);
            dateTv.setText("Ngày chụp: " + date);
            dateTv.setTextColor(Color.parseColor("#B8D0D4"));
            dateTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            titleCol.addView(dateTv);
        }
        topBar.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageButton closeBtn = new ImageButton(this);
        closeBtn.setImageResource(R.drawable.ic_close);
        closeBtn.setBackgroundResource(R.drawable.btn_header);
        closeBtn.setContentDescription("Đóng");
        closeBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        int btnSize = UiHelper.dp(this, 44);
        topBar.addView(closeBtn, new LinearLayout.LayoutParams(btnSize, btnSize));

        root.addView(topBar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        // Bottom hint bar
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 10), UiHelper.dp(this, 16), UiHelper.dp(this, 14));
        TextView hint = new TextView(this);
        hint.setText("Chụm 2 ngón hoặc chạm đúp để phóng to / thu nhỏ");
        hint.setTextColor(Color.parseColor("#B8D0D4"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        bottomBar.addView(hint);

        root.addView(bottomBar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        setContentView(root);
        EdgeToEdgeHelper.applyDark(this, root, topBar, bottomBar, UiHelper.COLOR_PHOTO_BG);

        loadImage(path);
    }

    private void loadImage(final String path) {
        if (path == null || path.isEmpty()) {
            progressBar.setVisibility(View.GONE);
            errorView.setText("Không tìm thấy đường dẫn ảnh.");
            errorView.setVisibility(View.VISIBLE);
            return;
        }
        final File file = new File(path);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Bitmap bmp = ImageHelper.decodeSampled(file, 2048);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) {
                            if (bmp != null) {
                                bmp.recycle();
                            }
                            return;
                        }
                        progressBar.setVisibility(View.GONE);
                        if (bmp == null) {
                            errorView.setText("Không thể mở tệp ảnh. Tệp có thể đã bị xóa hoặc hỏng.");
                            errorView.setVisibility(View.VISIBLE);
                        } else {
                            imageView.setImageBitmap(bmp);
                        }
                    }
                });
            }
        }).start();
    }

    /**
     * Lightweight ImageView with pinch zoom, drag pan, and double-tap zoom.
     */
    private static final class ZoomImageView extends ImageView {
        private static final float MIN_SCALE = 1.0f;
        private static final float MAX_SCALE = 5.0f;

        private final Matrix drawMatrix = new Matrix();
        private final float[] matrixValues = new float[9];
        private final ScaleGestureDetector scaleDetector;
        private final GestureDetector gestureDetector;

        private float baseScale = 1.0f;
        private float currentScale = 1.0f;
        private float lastX;
        private float lastY;
        private boolean isDragging = false;
        private int viewW;
        private int viewH;
        private boolean initialized = false;

        ZoomImageView(Context context) {
            super(context);
            setScaleType(ScaleType.MATRIX);

            scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override
                public boolean onScale(ScaleGestureDetector detector) {
                    if (!initialized) {
                        return false;
                    }
                    float factor = detector.getScaleFactor();
                    float target = currentScale * factor;
                    if (target < MIN_SCALE) {
                        factor = MIN_SCALE / currentScale;
                    } else if (target > MAX_SCALE) {
                        factor = MAX_SCALE / currentScale;
                    }
                    currentScale *= factor;
                    drawMatrix.postScale(factor, factor, detector.getFocusX(), detector.getFocusY());
                    clampTranslation();
                    setImageMatrix(drawMatrix);
                    return true;
                }
            });

            gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onDoubleTap(MotionEvent e) {
                    if (!initialized) {
                        return false;
                    }
                    if (currentScale > 1.2f) {
                        fitImage();
                    } else {
                        float target = 2.5f;
                        float factor = target / currentScale;
                        currentScale = target;
                        drawMatrix.postScale(factor, factor, e.getX(), e.getY());
                        clampTranslation();
                        setImageMatrix(drawMatrix);
                    }
                    return true;
                }
            });
        }

        @Override
        public void setImageBitmap(Bitmap bm) {
            super.setImageBitmap(bm);
            initialized = false;
            fitImage();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            viewW = w;
            viewH = h;
            fitImage();
        }

        private void fitImage() {
            Drawable d = getDrawable();
            if (d == null || viewW <= 0 || viewH <= 0) {
                return;
            }
            int dw = d.getIntrinsicWidth();
            int dh = d.getIntrinsicHeight();
            if (dw <= 0 || dh <= 0) {
                return;
            }
            baseScale = Math.min((float) viewW / dw, (float) viewH / dh);
            currentScale = 1.0f;
            float tx = (viewW - dw * baseScale) / 2f;
            float ty = (viewH - dh * baseScale) / 2f;
            drawMatrix.reset();
            drawMatrix.postScale(baseScale, baseScale);
            drawMatrix.postTranslate(tx, ty);
            setImageMatrix(drawMatrix);
            initialized = true;
        }

        private void clampTranslation() {
            Drawable d = getDrawable();
            if (d == null) {
                return;
            }
            drawMatrix.getValues(matrixValues);
            float scaleX = matrixValues[Matrix.MSCALE_X];
            float scaleY = matrixValues[Matrix.MSCALE_Y];
            float transX = matrixValues[Matrix.MTRANS_X];
            float transY = matrixValues[Matrix.MTRANS_Y];
            float contentW = d.getIntrinsicWidth() * scaleX;
            float contentH = d.getIntrinsicHeight() * scaleY;

            float dx = 0f;
            float dy = 0f;
            if (contentW <= viewW) {
                dx = (viewW - contentW) / 2f - transX;
            } else {
                if (transX > 0f) {
                    dx = -transX;
                } else if (transX + contentW < viewW) {
                    dx = viewW - (transX + contentW);
                }
            }
            if (contentH <= viewH) {
                dy = (viewH - contentH) / 2f - transY;
            } else {
                if (transY > 0f) {
                    dy = -transY;
                } else if (transY + contentH < viewH) {
                    dy = viewH - (transY + contentH);
                }
            }
            drawMatrix.postTranslate(dx, dy);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            boolean handled = scaleDetector.onTouchEvent(event);
            handled = gestureDetector.onTouchEvent(event) || handled;

            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                lastX = event.getX();
                lastY = event.getY();
                isDragging = true;
            } else if (action == MotionEvent.ACTION_MOVE && isDragging && !scaleDetector.isInProgress()) {
                if (currentScale > 1.01f) {
                    float dx = event.getX() - lastX;
                    float dy = event.getY() - lastY;
                    drawMatrix.postTranslate(dx, dy);
                    clampTranslation();
                    setImageMatrix(drawMatrix);
                }
                lastX = event.getX();
                lastY = event.getY();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                isDragging = false;
            }
            return true;
        }
    }
}
