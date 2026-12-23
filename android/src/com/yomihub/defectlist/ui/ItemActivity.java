package com.yomihub.defectlist.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.yomihub.defectlist.R;
import com.yomihub.defectlist.core.Model;
import com.yomihub.defectlist.provider.CameraTempProvider;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Defect item detail editor with EXIF-aware camera capture, multi-photo selection,
 * and full process-death/rotation resilience for pending camera intents.
 */
public class ItemActivity extends Activity {
    public static final String EXTRA_PROJECT_ID = "project_id";
    public static final String EXTRA_ROOM_ID = "room_id";
    public static final String EXTRA_ITEM_ID = "item_id";

    private static final String PREFS_PENDING_CAM = "ydl_pending_cam";
    private static final String KEY_PROJECT_ID = "project_id";
    private static final String KEY_ROOM_ID = "room_id";
    private static final String KEY_ITEM_ID = "item_id";
    private static final String KEY_PENDING_PATH = "pending_camera_path";
    private static final String KEY_PENDING_KIND = "pending_photo_kind";

    private static final String KIND_BEFORE = "before";
    private static final String KIND_AFTER = "after";

    private static final int REQ_CAMERA = 3001;
    private static final int REQ_PICK_PHOTOS = 3002;

    private DefectApp app;
    private String projectId;
    private String roomId;
    private String itemId;
    private String pendingCameraPath;
    private String pendingPhotoKind;

    private Model.Project project;
    private Model.Room room;
    private Model.DefectItem item;

    private TextView headerTitle;
    private TextView headerSub;
    private TextView headerBadge;
    private EditText textInput;
    private AutoCompleteTextView contractorInput;
    private Spinner statusSpinner;
    private TextView reviewDateView;
    private EditText noteInput;
    private TextView beforeCountView;
    private LinearLayout beforeGrid;
    private TextView afterCountView;
    private LinearLayout afterGrid;

    private boolean suppressBindings = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        app = (DefectApp) getApplication();

        restoreIdentifiers(savedInstanceState);
        if (!resolveItem()) {
            UiHelper.toast(this, "Không tìm thấy lỗi này nữa.");
            finish();
            return;
        }

        buildUi();
        bindItem();
    }

    private void restoreIdentifiers(Bundle savedInstanceState) {
        if (savedInstanceState != null) {
            projectId = savedInstanceState.getString(KEY_PROJECT_ID);
            roomId = savedInstanceState.getString(KEY_ROOM_ID);
            itemId = savedInstanceState.getString(KEY_ITEM_ID);
            pendingCameraPath = savedInstanceState.getString(KEY_PENDING_PATH);
            pendingPhotoKind = savedInstanceState.getString(KEY_PENDING_KIND);
        } else {
            Intent it = getIntent();
            if (it != null) {
                projectId = it.getStringExtra(EXTRA_PROJECT_ID);
                roomId = it.getStringExtra(EXTRA_ROOM_ID);
                itemId = it.getStringExtra(EXTRA_ITEM_ID);
            }
        }

        // Fall back to SharedPreferences in case system killed the process while Camera was open
        SharedPreferences sp = getSharedPreferences(PREFS_PENDING_CAM, MODE_PRIVATE);
        if (pendingCameraPath == null || pendingCameraPath.isEmpty()) {
            String savedPath = sp.getString(KEY_PENDING_PATH, null);
            String savedItem = sp.getString(KEY_ITEM_ID, null);
            if (savedPath != null && !savedPath.isEmpty() && (itemId == null || itemId.equals(savedItem))) {
                pendingCameraPath = savedPath;
                pendingPhotoKind = sp.getString(KEY_PENDING_KIND, KIND_BEFORE);
                if (projectId == null || projectId.isEmpty()) {
                    projectId = sp.getString(KEY_PROJECT_ID, null);
                }
                if (roomId == null || roomId.isEmpty()) {
                    roomId = sp.getString(KEY_ROOM_ID, null);
                }
                if (itemId == null || itemId.isEmpty()) {
                    itemId = savedItem;
                }
            }
        }
    }

    private void persistPendingCamera() {
        SharedPreferences sp = getSharedPreferences(PREFS_PENDING_CAM, MODE_PRIVATE);
        sp.edit()
                .putString(KEY_PROJECT_ID, projectId)
                .putString(KEY_ROOM_ID, roomId)
                .putString(KEY_ITEM_ID, itemId)
                .putString(KEY_PENDING_PATH, pendingCameraPath)
                .putString(KEY_PENDING_KIND, pendingPhotoKind)
                .commit();
    }

    private void clearPendingCamera() {
        pendingCameraPath = null;
        pendingPhotoKind = null;
        getSharedPreferences(PREFS_PENDING_CAM, MODE_PRIVATE).edit().clear().commit();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_PROJECT_ID, projectId);
        outState.putString(KEY_ROOM_ID, roomId);
        outState.putString(KEY_ITEM_ID, itemId);
        outState.putString(KEY_PENDING_PATH, pendingCameraPath);
        outState.putString(KEY_PENDING_KIND, pendingPhotoKind);
    }

    private static ItemActivity current;

    @Override
    protected void onResume() {
        super.onResume();
        current = this;
    }

    @Override
    protected void onDestroy() {
        if (current == this) {
            current = null;
        }
        super.onDestroy();
    }

    private boolean resolveItem() {
        Model.AppState st = app.getState();
        if (st == null || st.projects == null) {
            return false;
        }
        for (Model.Project p : st.projects) {
            if (projectId != null && !projectId.isEmpty() && !p.id.equals(projectId)) {
                continue;
            }
            for (Model.Room r : p.rooms) {
                if (roomId != null && !roomId.isEmpty() && !r.id.equals(roomId)) {
                    continue;
                }
                for (Model.DefectItem it : r.items) {
                    if (it.id.equals(itemId)) {
                        project = p;
                        room = r;
                        item = it;
                        projectId = p.id;
                        roomId = r.id;
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    protected void onPause() {
        app.flushNow();
        super.onPause();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        app.flushNow();
        super.onBackPressed();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(UiHelper.COLOR_BG);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(UiHelper.COLOR_HEADER_BG);
        header.setPadding(UiHelper.dp(this, 10), UiHelper.dp(this, 10), UiHelper.dp(this, 14), UiHelper.dp(this, 10));
        header.setElevation(UiHelper.dp(this, 3));

        ImageButton backBtn = new ImageButton(this);
        backBtn.setImageResource(R.drawable.ic_back);
        backBtn.setBackgroundResource(R.drawable.btn_header);
        backBtn.setContentDescription("Quay lại");
        backBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                app.flushNow();
                finish();
            }
        });
        int bSize = UiHelper.dp(this, 44);
        LinearLayout.LayoutParams bbLp = new LinearLayout.LayoutParams(bSize, bSize);
        bbLp.rightMargin = UiHelper.dp(this, 10);
        header.addView(backBtn, bbLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        headerTitle = new TextView(this);
        headerTitle.setTextColor(Color.WHITE);
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        headerTitle.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(headerTitle);

        headerSub = new TextView(this);
        headerSub.setTextColor(UiHelper.COLOR_HEADER_SUB);
        headerSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        headerSub.setSingleLine(true);
        headerSub.setEllipsize(TextUtils.TruncateAt.END);
        titleCol.addView(headerSub);
        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        headerBadge = new TextView(this);
        header.addView(headerBadge);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 24));

        // Details card
        LinearLayout detailCard = UiHelper.makeCard(this);
        detailCard.addView(UiHelper.makeLabel(this, "Nội dung lỗi"));
        textInput = new EditText(this);
        textInput.setBackgroundResource(R.drawable.bg_input);
        textInput.setGravity(Gravity.TOP | Gravity.START);
        textInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        textInput.setMinLines(3);
        textInput.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
        textInput.setTextColor(UiHelper.COLOR_INK);
        textInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        textInput.addTextChangedListener(new SimpleWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressBindings || app.isReadOnly() || item == null) {
                    return;
                }
                item.text = s.toString();
                app.scheduleSave();
            }
        });
        LinearLayout.LayoutParams tiLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tiLp.bottomMargin = UiHelper.dp(this, 12);
        detailCard.addView(textInput, tiLp);

        detailCard.addView(UiHelper.makeLabel(this, "Nhà thầu"));
        contractorInput = new AutoCompleteTextView(this);
        contractorInput.setBackgroundResource(R.drawable.bg_input);
        contractorInput.setSingleLine(true);
        contractorInput.setThreshold(0);
        contractorInput.setHint("Chọn hoặc nhập tên nhà thầu");
        contractorInput.setHintTextColor(Color.parseColor("#8CA0A7"));
        contractorInput.setPadding(UiHelper.dp(this, 12), 0, UiHelper.dp(this, 12), 0);
        contractorInput.setTextColor(UiHelper.COLOR_INK);
        contractorInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        ArrayAdapter<String> cAdapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_dropdown_item_1line, Model.DEFAULT_CONTRACTORS);
        contractorInput.setAdapter(cAdapter);
        contractorInput.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                contractorInput.showDropDown();
            }
        });
        contractorInput.addTextChangedListener(new SimpleWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressBindings || app.isReadOnly() || item == null) {
                    return;
                }
                item.contractor = s.toString();
                app.scheduleSave();
            }
        });
        LinearLayout.LayoutParams ciLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 48));
        ciLp.bottomMargin = UiHelper.dp(this, 12);
        detailCard.addView(contractorInput, ciLp);

        detailCard.addView(UiHelper.makeLabel(this, "Trạng thái"));
        statusSpinner = new Spinner(this);
        statusSpinner.setBackgroundResource(R.drawable.bg_spinner);
        statusSpinner.setPadding(UiHelper.dp(this, 10), 0, UiHelper.dp(this, 30), 0);
        ArrayAdapter<String> stAdapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, Model.STATUSES);
        stAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        statusSpinner.setAdapter(stAdapter);
        statusSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (suppressBindings || app.isReadOnly() || item == null) {
                    return;
                }
                String chosen = Model.STATUSES[position];
                if (!chosen.equals(item.status)) {
                    item.status = chosen;
                    if (Model.isReviewStatus(chosen)) {
                        item.reviewDate = Model.today();
                        reviewDateView.setText(item.reviewDate);
                    }
                    UiHelper.styleStatusBadge(headerBadge, item.status);
                    app.scheduleSave();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        LinearLayout.LayoutParams ssLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 48));
        ssLp.bottomMargin = UiHelper.dp(this, 12);
        detailCard.addView(statusSpinner, ssLp);

        detailCard.addView(UiHelper.makeLabel(this, "Ngày tái kiểm"));
        LinearLayout rdRow = new LinearLayout(this);
        rdRow.setOrientation(LinearLayout.HORIZONTAL);
        rdRow.setGravity(Gravity.CENTER_VERTICAL);
        reviewDateView = new TextView(this);
        reviewDateView.setBackgroundResource(R.drawable.bg_input);
        reviewDateView.setGravity(Gravity.CENTER_VERTICAL);
        reviewDateView.setPadding(UiHelper.dp(this, 12), 0, UiHelper.dp(this, 12), 0);
        reviewDateView.setTextColor(UiHelper.COLOR_INK);
        reviewDateView.setHintTextColor(Color.parseColor("#8CA0A7"));
        reviewDateView.setHint("Chưa chọn ngày");
        reviewDateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        reviewDateView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (app.isReadOnly() || item == null) {
                    return;
                }
                UiHelper.showDatePicker(ItemActivity.this, item.reviewDate, new UiHelper.DatePickedListener() {
                    @Override
                    public void onDatePicked(String ymd) {
                        item.reviewDate = ymd;
                        reviewDateView.setText(ymd);
                        app.scheduleSave();
                    }
                });
            }
        });
        LinearLayout.LayoutParams rdvLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 48), 1f);
        rdvLp.rightMargin = UiHelper.dp(this, 8);
        rdRow.addView(reviewDateView, rdvLp);

        Button clearDateBtn = UiHelper.makeSecondaryButton(this, "Xóa ngày");
        clearDateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (app.isReadOnly() || item == null) {
                    return;
                }
                item.reviewDate = "";
                reviewDateView.setText("");
                app.scheduleSave();
            }
        });
        rdRow.addView(clearDateBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, UiHelper.dp(this, 48)));
        LinearLayout.LayoutParams rdrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rdrLp.bottomMargin = UiHelper.dp(this, 12);
        detailCard.addView(rdRow, rdrLp);

        detailCard.addView(UiHelper.makeLabel(this, "Ghi chú"));
        noteInput = new EditText(this);
        noteInput.setBackgroundResource(R.drawable.bg_input);
        noteInput.setGravity(Gravity.TOP | Gravity.START);
        noteInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        noteInput.setMinLines(2);
        noteInput.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
        noteInput.setTextColor(UiHelper.COLOR_INK);
        noteInput.setHint("Ghi chú bổ sung (tùy chọn)");
        noteInput.setHintTextColor(Color.parseColor("#8CA0A7"));
        noteInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        noteInput.addTextChangedListener(new SimpleWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressBindings || app.isReadOnly() || item == null) {
                    return;
                }
                item.note = s.toString();
                app.scheduleSave();
            }
        });
        detailCard.addView(noteInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(detailCard);

        // Before photos card
        LinearLayout beforeCard = UiHelper.makeCard(this);
        beforeCountView = buildPhotoGroupHeader(beforeCard, "Ảnh hiện trạng");
        beforeGrid = new LinearLayout(this);
        beforeGrid.setOrientation(LinearLayout.VERTICAL);
        beforeCard.addView(beforeGrid);
        beforeCard.addView(buildPhotoButtons(KIND_BEFORE));
        body.addView(beforeCard);

        // After photos card
        LinearLayout afterCard = UiHelper.makeCard(this);
        afterCountView = buildPhotoGroupHeader(afterCard, "Ảnh tái kiểm");
        afterGrid = new LinearLayout(this);
        afterGrid.setOrientation(LinearLayout.VERTICAL);
        afterCard.addView(afterGrid);
        afterCard.addView(buildPhotoButtons(KIND_AFTER));
        body.addView(afterCard);

        // Delete defect button
        Button deleteBtn = UiHelper.makeDangerButton(this, "Xóa lỗi này");
        deleteBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDeleteItem();
            }
        });
        LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        delLp.topMargin = UiHelper.dp(this, 4);
        body.addView(deleteBtn, delLp);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        EdgeToEdgeHelper.apply(this, root, header, scroll);
    }

    private TextView buildPhotoGroupHeader(LinearLayout card, String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiHelper.dp(this, 10);
        row.addView(UiHelper.makeSectionTitle(this, title),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView countTv = new TextView(this);
        countTv.setTextColor(UiHelper.COLOR_MUTED);
        countTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        row.addView(countTv);
        card.addView(row, lp);
        return countTv;
    }

    private LinearLayout buildPhotoButtons(final String kind) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiHelper.dp(this, 8);
        row.setLayoutParams(lp);

        Button camBtn = UiHelper.makeSoftButton(this, "Chụp ảnh");
        camBtn.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_camera, 0, 0, 0);
        camBtn.setCompoundDrawablePadding(UiHelper.dp(this, 6));
        camBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchCamera(kind);
            }
        });
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cLp.rightMargin = UiHelper.dp(this, 8);
        row.addView(camBtn, cLp);

        Button pickBtn = UiHelper.makeSecondaryButton(this, "+ Chọn ảnh");
        pickBtn.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_gallery, 0, 0, 0);
        pickBtn.setCompoundDrawablePadding(UiHelper.dp(this, 6));
        pickBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchGalleryPicker(kind);
            }
        });
        row.addView(pickBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        return row;
    }

    private void bindItem() {
        suppressBindings = true;
        headerTitle.setText(item.code());
        String sub = (project != null ? project.name : "")
                + (room != null ? "  ·  " + room.name : "");
        headerSub.setText(sub);
        UiHelper.styleStatusBadge(headerBadge, item.status);

        textInput.setText(item.text != null ? item.text : "");
        contractorInput.setText(item.contractor != null ? item.contractor : "");
        reviewDateView.setText(item.reviewDate != null ? item.reviewDate : "");
        noteInput.setText(item.note != null ? item.note : "");

        int stIdx = 0;
        for (int i = 0; i < Model.STATUSES.length; i++) {
            if (Model.STATUSES[i].equals(item.status)) {
                stIdx = i;
                break;
            }
        }
        statusSpinner.setSelection(stIdx, false);
        suppressBindings = false;

        boolean editable = !app.isReadOnly();
        textInput.setEnabled(editable);
        contractorInput.setEnabled(editable);
        statusSpinner.setEnabled(editable);
        noteInput.setEnabled(editable);

        renderPhotos();
    }

    private void renderPhotos() {
        if (item.before == null) {
            item.before = new ArrayList<Model.PhotoRef>();
        }
        if (item.after == null) {
            item.after = new ArrayList<Model.PhotoRef>();
        }
        renderPhotoGrid(beforeGrid, beforeCountView, item.before, KIND_BEFORE);
        renderPhotoGrid(afterGrid, afterCountView, item.after, KIND_AFTER);
    }

    private void renderPhotoGrid(
            LinearLayout container,
            TextView countView,
            final List<Model.PhotoRef> photos,
            final String kind
    ) {
        container.removeAllViews();
        countView.setText(photos.size() + " ảnh");
        if (photos.isEmpty()) {
            return;
        }

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int availW = screenW - UiHelper.dp(this, 60);
        int thumbW = UiHelper.dp(this, 104);
        int thumbH = UiHelper.dp(this, 90);
        int gap = UiHelper.dp(this, 8);
        int perRow = Math.max(2, (availW + gap) / (thumbW + gap));

        final File photosDir = app.getStore().getPhotosDir();
        final String label = KIND_BEFORE.equals(kind) ? (item.code() + " · Ảnh hiện trạng") : (item.code() + " · Ảnh tái kiểm");

        LinearLayout currentRow = null;
        for (int i = 0; i < photos.size(); i++) {
            if (i % perRow == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = gap;
                container.addView(currentRow, rLp);
            }

            final Model.PhotoRef ref = photos.get(i);
            final File imgFile = (ref != null && ref.file != null) ? new File(photosDir, ref.file) : null;

            FrameLayout tile = new FrameLayout(this);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(thumbW, thumbH);
            if ((i + 1) % perRow != 0) {
                tLp.rightMargin = gap;
            }
            tile.setLayoutParams(tLp);

            final ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Color.parseColor("#E3EBEE"));
            if (imgFile != null && imgFile.exists()) {
                Bitmap bmp = ImageHelper.decodeSampled(imgFile, 320);
                if (bmp != null) {
                    iv.setImageBitmap(bmp);
                }
            }
            iv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (imgFile == null || !imgFile.exists()) {
                        UiHelper.toast(ItemActivity.this, "Không tìm thấy tệp ảnh.");
                        return;
                    }
                    Intent it = new Intent(ItemActivity.this, PhotoActivity.class);
                    it.putExtra(PhotoActivity.EXTRA_PHOTO_PATH, imgFile.getAbsolutePath());
                    it.putExtra(PhotoActivity.EXTRA_PHOTO_LABEL, label);
                    it.putExtra(PhotoActivity.EXTRA_PHOTO_DATE, ref.date != null ? ref.date : "");
                    startActivity(it);
                }
            });
            tile.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            if (ref != null && ref.date != null && !ref.date.isEmpty()) {
                TextView dateCap = new TextView(this);
                dateCap.setText(ref.date);
                dateCap.setTextColor(Color.WHITE);
                dateCap.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
                dateCap.setBackgroundColor(Color.parseColor("#99152F3A"));
                dateCap.setPadding(UiHelper.dp(this, 4), UiHelper.dp(this, 1), UiHelper.dp(this, 4), UiHelper.dp(this, 1));
                FrameLayout.LayoutParams dLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
                dateCap.setGravity(Gravity.CENTER);
                tile.addView(dateCap, dLp);
            }

            if (!app.isReadOnly()) {
                ImageButton delBtn = new ImageButton(this);
                delBtn.setBackgroundResource(R.drawable.bg_thumb_close);
                delBtn.setImageResource(R.drawable.ic_close);
                delBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                int p = UiHelper.dp(this, 5);
                delBtn.setPadding(p, p, p, p);
                delBtn.setContentDescription("Xóa ảnh");
                delBtn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmDeletePhoto(photos, ref);
                    }
                });
                int size = UiHelper.dp(this, 28);
                FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.END);
                cLp.topMargin = UiHelper.dp(this, 3);
                cLp.rightMargin = UiHelper.dp(this, 3);
                tile.addView(delBtn, cLp);
            }

            currentRow.addView(tile);
        }
    }

    private void confirmDeletePhoto(final List<Model.PhotoRef> list, final Model.PhotoRef ref) {
        new AlertDialog.Builder(this)
                .setTitle("Xóa ảnh?")
                .setMessage("Bạn có chắc muốn xóa ảnh này khỏi lỗi " + item.code() + "?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        list.remove(ref);
                        List<String> removed = new ArrayList<String>();
                        if (ref != null && ref.file != null && !ref.file.isEmpty()) {
                            removed.add(ref.file);
                        }
                        try {
                            app.saveImmediateAndDeletePhotos(removed);
                            UiHelper.toast(ItemActivity.this, "Đã xóa ảnh.");
                        } catch (IOException e) {
                            list.add(ref);
                            UiHelper.toast(ItemActivity.this, "Lỗi khi lưu: " + e.getMessage());
                        }
                        renderPhotos();
                    }
                })
                .show();
    }

    private void confirmDeleteItem() {
        if (app.isReadOnly()) {
            UiHelper.toast(this, "Chế độ chỉ xem – không thể xóa.");
            return;
        }
        int photoCount = (item.before != null ? item.before.size() : 0)
                + (item.after != null ? item.after.size() : 0);
        new AlertDialog.Builder(this)
                .setTitle("Xóa lỗi " + item.code() + "?")
                .setMessage("Bạn có chắc muốn xóa lỗi này"
                        + (photoCount > 0 ? " cùng " + photoCount + " ảnh đính kèm" : "")
                        + "?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        List<String> removed = new ArrayList<String>();
                        if (item.before != null) {
                            for (Model.PhotoRef pr : item.before) {
                                if (pr != null && pr.file != null) {
                                    removed.add(pr.file);
                                }
                            }
                        }
                        if (item.after != null) {
                            for (Model.PhotoRef pr : item.after) {
                                if (pr != null && pr.file != null) {
                                    removed.add(pr.file);
                                }
                            }
                        }
                        room.items.remove(item);
                        try {
                            app.saveImmediateAndDeletePhotos(removed);
                            UiHelper.toast(ItemActivity.this, "Đã xóa lỗi " + item.code() + ".");
                            finish();
                        } catch (IOException e) {
                            room.items.add(item);
                            UiHelper.toast(ItemActivity.this, "Lỗi khi lưu: " + e.getMessage());
                        }
                    }
                })
                .show();
    }

    private void launchCamera(String kind) {
        if (app.isReadOnly()) {
            UiHelper.toast(this, "Chế độ chỉ xem – không thể thêm ảnh.");
            return;
        }
        // Persist all current text edits before camera takes foreground (and possibly triggers process death)
        app.flushNow();

        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) == null) {
            UiHelper.toast(this, "Không tìm thấy ứng dụng Camera trên thiết bị.");
            return;
        }

        File captureFile;
        Uri outputUri;
        try {
            captureFile = CameraTempProvider.createCaptureFile(this);
            outputUri = CameraTempProvider.uriForFile(this, captureFile);
        } catch (Exception e) {
            UiHelper.toast(this, "Không thể chuẩn bị tệp ảnh tạm: " + e.getMessage());
            return;
        }

        pendingCameraPath = captureFile.getAbsolutePath();
        pendingPhotoKind = kind;
        persistPendingCamera();

        intent.putExtra(MediaStore.EXTRA_OUTPUT, outputUri);
        intent.setClipData(ClipData.newRawUri("camera_capture", outputUri));
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQ_CAMERA);
        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            captureFile.delete();
            clearPendingCamera();
            UiHelper.toast(this, "Không thể mở ứng dụng Camera.");
        }
    }

    private void launchGalleryPicker(String kind) {
        if (app.isReadOnly()) {
            UiHelper.toast(this, "Chế độ chỉ xem – không thể thêm ảnh.");
            return;
        }
        app.flushNow();
        pendingPhotoKind = kind;
        pendingCameraPath = null;
        persistPendingCamera();

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(intent, REQ_PICK_PHOTOS);
        } catch (Exception e) {
            clearPendingCamera();
            UiHelper.toast(this, "Không thể mở trình chọn ảnh.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_CAMERA) {
            final String path = pendingCameraPath;
            final String kind = pendingPhotoKind != null ? pendingPhotoKind : KIND_BEFORE;
            clearPendingCamera();

            if (resultCode != RESULT_OK || path == null || path.isEmpty()) {
                if (path != null && !path.isEmpty()) {
                    File f = new File(path);
                    if (f.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        f.delete();
                    }
                }
                return;
            }
            importCapturedFile(new File(path), kind);
        } else if (requestCode == REQ_PICK_PHOTOS) {
            final String kind = pendingPhotoKind != null ? pendingPhotoKind : KIND_BEFORE;
            clearPendingCamera();
            if (resultCode != RESULT_OK || data == null) {
                return;
            }
            List<Uri> uris = new ArrayList<Uri>();
            ClipData clip = data.getClipData();
            if (clip != null && clip.getItemCount() > 0) {
                for (int i = 0; i < clip.getItemCount(); i++) {
                    Uri u = clip.getItemAt(i).getUri();
                    if (u != null) {
                        uris.add(u);
                    }
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            if (!uris.isEmpty()) {
                importGalleryUris(uris, kind);
            }
        }
    }

    private void importCapturedFile(final File srcFile, final String kind) {
        final File photosDir = app.getStore().getPhotosDir();
        final Dialog busy = UiHelper.showBusyDialog(this, "Đang xử lý ảnh chụp…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                Model.PhotoRef ref = null;
                Exception err = null;
                try {
                    ref = ImageHelper.saveCompressedPhoto(ItemActivity.this, srcFile, photosDir);
                } catch (OutOfMemoryError e) {
                    err = new IOException("Thiết bị không đủ bộ nhớ.");
                } catch (Exception e) {
                    err = e;
                } finally {
                    if (srcFile.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        srcFile.delete();
                    }
                }
                final Model.PhotoRef finalRef = ref;
                final Exception finalErr = err;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        UiHelper.safeDismiss(ItemActivity.this, busy);
                        if (finalErr != null || finalRef == null) {
                            UiHelper.toast(app, "Không thể lưu ảnh: "
                                    + (finalErr != null ? finalErr.getMessage() : "Lỗi không xác định"));
                            return;
                        }
                        targetList(kind).add(finalRef);
                        try {
                            app.saveImmediateAndDeletePhotos(Collections.<String>emptyList());
                            UiHelper.toast(app, "Đã thêm ảnh.");
                        } catch (IOException e) {
                            UiHelper.toast(app, "Lỗi lưu trạng thái: " + e.getMessage());
                        }
                        showImported();
                    }
                });
            }
        }).start();
    }

    private void importGalleryUris(final List<Uri> uris, final String kind) {
        final File photosDir = app.getStore().getPhotosDir();
        final Dialog busy = UiHelper.showBusyDialog(this, "Đang nén " + uris.size() + " ảnh…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Model.PhotoRef> added = new ArrayList<Model.PhotoRef>();
                int failedCount = 0;
                for (Uri uri : uris) {
                    try {
                        Model.PhotoRef ref = ImageHelper.saveCompressedPhoto(ItemActivity.this, uri, photosDir);
                        added.add(ref);
                    } catch (OutOfMemoryError e) {
                        failedCount++;
                    } catch (Exception e) {
                        failedCount++;
                    }
                }
                final int finalFailed = failedCount;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        UiHelper.safeDismiss(ItemActivity.this, busy);
                        if (!added.isEmpty()) {
                            targetList(kind).addAll(added);
                            try {
                                app.saveImmediateAndDeletePhotos(Collections.<String>emptyList());
                            } catch (IOException e) {
                                UiHelper.toast(app, "Lỗi lưu trạng thái: " + e.getMessage());
                            }
                            showImported();
                        }
                        if (finalFailed == 0) {
                            UiHelper.toast(app, "Đã thêm " + added.size() + " ảnh.");
                        } else {
                            UiHelper.toast(app, "Đã thêm " + added.size() + " ảnh (" + finalFailed + " ảnh lỗi).");
                        }
                    }
                });
            }
        }).start();
    }

    /** The item lives in the app, so a screen rotated away still gets its photo; the new screen redraws. */
    private void showImported() {
        if (!isDestroyed()) {
            renderPhotos();
        } else if (current != null && current != this && !current.isDestroyed()) {
            current.renderPhotos();
        }
    }

    private List<Model.PhotoRef> targetList(String kind) {
        if (KIND_AFTER.equals(kind)) {
            if (item.after == null) {
                item.after = new ArrayList<Model.PhotoRef>();
            }
            return item.after;
        }
        if (item.before == null) {
            item.before = new ArrayList<Model.PhotoRef>();
        }
        return item.before;
    }

    private abstract static class SimpleWatcher implements TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }
    }
}
