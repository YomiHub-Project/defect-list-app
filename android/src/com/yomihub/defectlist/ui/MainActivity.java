package com.yomihub.defectlist.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintManager;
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
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.yomihub.defectlist.R;
import com.yomihub.defectlist.core.Backup;
import com.yomihub.defectlist.core.FileNaming;
import com.yomihub.defectlist.core.JsonStore;
import com.yomihub.defectlist.core.Model;
import com.yomihub.defectlist.core.ReportHtml;
import com.yomihub.defectlist.core.ReportXlsx;
import com.yomihub.defectlist.core.ReportZip;
import com.yomihub.defectlist.provider.ShareProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Primary single-column screen for managing projects, rooms, defect entry, filtering, and exports.
 */
public class MainActivity extends Activity implements DefectApp.SaveStateListener {
    private static final int REQ_EXPORT_BACKUP = 2001;
    private static final int REQ_RESTORE_BACKUP = 2002;

    private static final String[] FILTER_VALUES = new String[]{
            "all",
            "noPhoto",
            Model.STATUS_PENDING,
            Model.STATUS_DONE,
            Model.STATUS_PASS,
            Model.STATUS_FAIL
    };
    private static final String[] FILTER_LABELS = new String[]{
            "Tất cả",
            "Chưa có ảnh",
            Model.STATUS_PENDING,
            Model.STATUS_DONE,
            Model.STATUS_PASS,
            Model.STATUS_FAIL
    };
    private static final String[] SCOPE_VALUES = new String[]{
            "room",
            "project",
            "filtered"
    };
    private static final String[] SCOPE_LABELS = new String[]{
            "Khu vực đang chọn",
            "Toàn bộ dự án",
            "Các lỗi đang lọc"
    };

    private DefectApp app;

    private LinearLayout bannerCard;
    private TextView bannerText;
    private TextView bannerDetailBtn;
    private Spinner projectSpinner;
    private Spinner roomSpinner;
    private TextView dateValueView;
    private TextView statTotal;
    private TextView statPictured;
    private TextView statDone;
    private TextView statPassed;
    private ProgressBar progressBar;
    private TextView progressText;
    private TextView saveStateView;
    private EditText draftInput;
    private EditText searchInput;
    private Spinner filterSpinner;
    private TextView listCountTag;
    private LinearLayout itemsContainer;
    private Spinner scopeSpinner;

    private boolean suppressSpinners = false;
    private boolean suppressDraftWatcher = false;
    private String searchQuery = "";
    private String currentFilter = "all";
    private String lastHandledBackMessage = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        app = (DefectApp) getApplication();

        if (savedInstanceState != null) {
            searchQuery = savedInstanceState.getString("searchQuery", "");
            currentFilter = savedInstanceState.getString("currentFilter", "all");
        }

        buildUi();
        refreshAll();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("searchQuery", searchQuery);
        outState.putString("currentFilter", currentFilter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        app.addSaveStateListener(this);
        refreshAll();
    }

    @Override
    protected void onPause() {
        app.removeSaveStateListener(this);
        app.flushNow();
        super.onPause();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        app.flushNow();
        super.onBackPressed();
    }

    @Override
    public void onSaveStateChanged(String saveState, String message) {
        if (saveStateView == null) {
            return;
        }
        saveStateView.setText(message != null ? message : "");
        if (DefectApp.SAVE_ERROR.equals(saveState) || DefectApp.SAVE_READONLY.equals(saveState)) {
            saveStateView.setTextColor(UiHelper.COLOR_DANGER);
        } else if (DefectApp.SAVE_SAVING.equals(saveState)) {
            saveStateView.setTextColor(UiHelper.COLOR_PRIMARY);
        } else {
            saveStateView.setTextColor(UiHelper.COLOR_MUTED);
        }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(UiHelper.COLOR_BG);

        // Sticky top header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(UiHelper.COLOR_HEADER_BG);
        header.setPadding(UiHelper.dp(this, 16), UiHelper.dp(this, 12), UiHelper.dp(this, 16), UiHelper.dp(this, 12));
        header.setElevation(UiHelper.dp(this, 3));

        ImageView mark = new ImageView(this);
        mark.setBackgroundResource(R.drawable.bg_mark);
        mark.setImageResource(R.drawable.ic_check);
        mark.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int markPad = UiHelper.dp(this, 7);
        mark.setPadding(markPad, markPad, markPad, markPad);
        LinearLayout.LayoutParams markLp = new LinearLayout.LayoutParams(UiHelper.dp(this, 40), UiHelper.dp(this, 40));
        markLp.rightMargin = UiHelper.dp(this, 11);
        header.addView(mark, markLp);

        LinearLayout brandCol = new LinearLayout(this);
        brandCol.setOrientation(LinearLayout.VERTICAL);
        TextView appTitle = new TextView(this);
        appTitle.setText(R.string.app_name);
        appTitle.setTextColor(Color.WHITE);
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        appTitle.setSingleLine(true);
        appTitle.setEllipsize(TextUtils.TruncateAt.END);
        brandCol.addView(appTitle);

        TextView appSub = new TextView(this);
        appSub.setText(R.string.app_subtitle);
        appSub.setTextColor(UiHelper.COLOR_HEADER_SUB);
        appSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        brandCol.addView(appSub);
        header.addView(brandCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageButton settingsBtn = new ImageButton(this);
        settingsBtn.setImageResource(R.drawable.ic_settings);
        settingsBtn.setBackgroundResource(R.drawable.btn_header);
        settingsBtn.setContentDescription("Cài đặt ứng dụng");
        settingsBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                app.flushNow();
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        int gSize = UiHelper.dp(this, 44);
        header.addView(settingsBtn, new LinearLayout.LayoutParams(gSize, gSize));

        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Scrollable single-column body
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 14), UiHelper.dp(this, 24));

        // Warning/Error banner
        bannerCard = new LinearLayout(this);
        bannerCard.setOrientation(LinearLayout.HORIZONTAL);
        bannerCard.setGravity(Gravity.CENTER_VERTICAL);
        bannerCard.setPadding(UiHelper.dp(this, 14), UiHelper.dp(this, 12), UiHelper.dp(this, 12), UiHelper.dp(this, 12));
        LinearLayout.LayoutParams bannerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bannerLp.bottomMargin = UiHelper.dp(this, 14);
        bannerCard.setLayoutParams(bannerLp);
        bannerCard.setVisibility(View.GONE);

        bannerText = new TextView(this);
        bannerText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        bannerCard.addView(bannerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        bannerDetailBtn = UiHelper.makeTextLink(this, "Chi tiết", UiHelper.COLOR_WARN_TEXT);
        bannerDetailBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                JsonStore.LoadResult lr = app.getLoadResult();
                String msg = (lr != null && lr.message != null && !lr.message.isEmpty())
                        ? lr.message
                        : lastHandledBackMessage;
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(app.isReadOnly() ? "Cảnh báo chế độ chỉ xem" : "Thông báo khôi phục dữ liệu")
                        .setMessage(msg)
                        .setPositiveButton("Đóng", null)
                        .show();
            }
        });
        bannerCard.addView(bannerDetailBtn);
        body.addView(bannerCard);

        // Card: Project & Room
        LinearLayout contextCard = UiHelper.makeCard(this);
        contextCard.addView(UiHelper.makeEyebrow(this, "DỰ ÁN & KHU VỰC"));

        contextCard.addView(UiHelper.makeLabel(this, "Dự án"));
        LinearLayout projRow = new LinearLayout(this);
        projRow.setOrientation(LinearLayout.HORIZONTAL);
        projRow.setGravity(Gravity.CENTER_VERTICAL);
        projectSpinner = makeStyledSpinner();
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 48), 1f);
        spLp.rightMargin = UiHelper.dp(this, 8);
        projRow.addView(projectSpinner, spLp);
        Button addProjBtn = UiHelper.makeSoftButton(this, "+");
        addProjBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        addProjBtn.setPadding(0, 0, 0, 0);
        addProjBtn.setContentDescription("Thêm dự án");
        addProjBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                promptAddProject();
            }
        });
        projRow.addView(addProjBtn, new LinearLayout.LayoutParams(UiHelper.dp(this, 48), UiHelper.dp(this, 48)));
        contextCard.addView(projRow);

        LinearLayout projActions = new LinearLayout(this);
        projActions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = UiHelper.dp(this, 4);
        actLp.bottomMargin = UiHelper.dp(this, 10);
        TextView renameProj = UiHelper.makeTextLink(this, "Đổi tên dự án", UiHelper.COLOR_PRIMARY);
        renameProj.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                promptRenameProject();
            }
        });
        TextView deleteProj = UiHelper.makeTextLink(this, "Xóa dự án", UiHelper.COLOR_DANGER);
        deleteProj.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDeleteProject();
            }
        });
        projActions.addView(renameProj);
        projActions.addView(deleteProj);
        contextCard.addView(projActions, actLp);

        contextCard.addView(UiHelper.makeLabel(this, "Tầng / phòng / khu vực"));
        LinearLayout roomRow = new LinearLayout(this);
        roomRow.setOrientation(LinearLayout.HORIZONTAL);
        roomRow.setGravity(Gravity.CENTER_VERTICAL);
        roomSpinner = makeStyledSpinner();
        LinearLayout.LayoutParams rpLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 48), 1f);
        rpLp.rightMargin = UiHelper.dp(this, 8);
        roomRow.addView(roomSpinner, rpLp);
        Button addRoomBtn = UiHelper.makeSoftButton(this, "+");
        addRoomBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        addRoomBtn.setPadding(0, 0, 0, 0);
        addRoomBtn.setContentDescription("Thêm khu vực");
        addRoomBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                promptAddRoom();
            }
        });
        roomRow.addView(addRoomBtn, new LinearLayout.LayoutParams(UiHelper.dp(this, 48), UiHelper.dp(this, 48)));
        contextCard.addView(roomRow);

        LinearLayout roomActions = new LinearLayout(this);
        roomActions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rActLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rActLp.topMargin = UiHelper.dp(this, 4);
        rActLp.bottomMargin = UiHelper.dp(this, 10);
        TextView renameRoom = UiHelper.makeTextLink(this, "Đổi tên khu vực", UiHelper.COLOR_PRIMARY);
        renameRoom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                promptRenameRoom();
            }
        });
        TextView deleteRoom = UiHelper.makeTextLink(this, "Xóa khu vực", UiHelper.COLOR_DANGER);
        deleteRoom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDeleteRoom();
            }
        });
        roomActions.addView(renameRoom);
        roomActions.addView(deleteRoom);
        contextCard.addView(roomActions, rActLp);

        contextCard.addView(UiHelper.makeLabel(this, "Ngày kiểm tra"));
        dateValueView = new TextView(this);
        dateValueView.setBackgroundResource(R.drawable.bg_input);
        dateValueView.setGravity(Gravity.CENTER_VERTICAL);
        dateValueView.setPadding(UiHelper.dp(this, 12), 0, UiHelper.dp(this, 12), 0);
        dateValueView.setTextColor(UiHelper.COLOR_INK);
        dateValueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        dateValueView.setMinHeight(UiHelper.dp(this, 48));
        dateValueView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final Model.Room room = Model.currentRoom(app.getState());
                if (room == null) {
                    return;
                }
                UiHelper.showDatePicker(MainActivity.this, room.date, new UiHelper.DatePickedListener() {
                    @Override
                    public void onDatePicked(String ymd) {
                        if (app.isReadOnly()) {
                            UiHelper.toast(MainActivity.this, "Chế độ chỉ xem – không thể sửa.");
                            return;
                        }
                        room.date = ymd;
                        dateValueView.setText(ymd);
                        app.scheduleSave();
                    }
                });
            }
        });
        contextCard.addView(dateValueView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 48)));

        body.addView(contextCard);

        // Summary stats (4 tiles) + progress bar + save status
        LinearLayout summaryRow = new LinearLayout(this);
        summaryRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams sumLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sumLp.bottomMargin = UiHelper.dp(this, 8);
        statTotal = addStatTile(summaryRow, "Tổng lỗi", UiHelper.COLOR_INK, false);
        statPictured = addStatTile(summaryRow, "Có ảnh", UiHelper.COLOR_INK, true);
        statDone = addStatTile(summaryRow, "Đã xử lý", UiHelper.COLOR_PRIMARY, true);
        statPassed = addStatTile(summaryRow, "Tái kiểm đạt", UiHelper.COLOR_PASS_FG, true);
        body.addView(summaryRow, sumLp);

        LinearLayout progRow = new LinearLayout(this);
        progRow.setOrientation(LinearLayout.HORIZONTAL);
        progRow.setGravity(Gravity.CENTER_VERTICAL);
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgressDrawable(getResources().getDrawable(R.drawable.progress_teal, getTheme()));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 8), 1f);
        pbLp.rightMargin = UiHelper.dp(this, 10);
        progRow.addView(progressBar, pbLp);

        progressText = new TextView(this);
        progressText.setText("0%");
        progressText.setTextColor(UiHelper.COLOR_INK);
        progressText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        progressText.setTypeface(Typeface.DEFAULT_BOLD);
        progRow.addView(progressText);
        body.addView(progRow);

        saveStateView = new TextView(this);
        saveStateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        saveStateView.setTextColor(UiHelper.COLOR_MUTED);
        LinearLayout.LayoutParams ssLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ssLp.topMargin = UiHelper.dp(this, 6);
        ssLp.bottomMargin = UiHelper.dp(this, 16);
        body.addView(saveStateView, ssLp);

        // Card: Import defect lines
        LinearLayout importCard = UiHelper.makeCard(this);
        LinearLayout impTitleRow = new LinearLayout(this);
        impTitleRow.setOrientation(LinearLayout.HORIZONTAL);
        impTitleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams itrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        itrLp.bottomMargin = UiHelper.dp(this, 10);
        impTitleRow.addView(UiHelper.makeSectionTitle(this, "Nhập danh sách lỗi"),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        impTitleRow.addView(makeTag("Mỗi dòng = 1 lỗi"));
        importCard.addView(impTitleRow, itrLp);

        draftInput = new EditText(this);
        draftInput.setBackgroundResource(R.drawable.bg_input);
        draftInput.setGravity(Gravity.TOP | Gravity.START);
        draftInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        draftInput.setMinLines(4);
        draftInput.setMaxLines(8);
        draftInput.setPadding(UiHelper.dp(this, 12), UiHelper.dp(this, 10), UiHelper.dp(this, 12), UiHelper.dp(this, 10));
        draftInput.setTextColor(UiHelper.COLOR_INK);
        draftInput.setHintTextColor(Color.parseColor("#8CA0A7"));
        draftInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        draftInput.setHint("Hở len chân tường\nBong mép giấy dán tường\nNẹp WC chưa hoàn thiện");
        importCard.addView(draftInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        draftInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (suppressDraftWatcher || app.isReadOnly()) {
                    return;
                }
                Model.Room room = Model.currentRoom(app.getState());
                if (room != null) {
                    room.draft = s.toString();
                    app.scheduleSave();
                }
            }
        });

        Button addLinesBtn = UiHelper.makePrimaryButton(this, "+ Thêm danh sách lỗi");
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        abLp.topMargin = UiHelper.dp(this, 10);
        addLinesBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleAddLines();
            }
        });
        importCard.addView(addLinesBtn, abLp);

        TextView impHint = UiHelper.makeHint(this, "Dán trực tiếp từ Zalo, Excel hoặc ghi chú. Danh sách hiện tại được giữ nguyên.");
        LinearLayout.LayoutParams ihLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ihLp.topMargin = UiHelper.dp(this, 8);
        importCard.addView(impHint, ihLp);

        body.addView(importCard);

        // List header + search & filter
        LinearLayout listHeader = new LinearLayout(this);
        listHeader.setOrientation(LinearLayout.HORIZONTAL);
        listHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lhLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lhLp.topMargin = UiHelper.dp(this, 6);
        lhLp.bottomMargin = UiHelper.dp(this, 10);
        listHeader.addView(UiHelper.makeSectionTitle(this, "Danh sách lỗi"),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        listCountTag = makeTag("0 lỗi");
        listHeader.addView(listCountTag);
        body.addView(listHeader, lhLp);

        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams frLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        frLp.bottomMargin = UiHelper.dp(this, 12);

        searchInput = new EditText(this);
        searchInput.setBackgroundResource(R.drawable.bg_input);
        searchInput.setSingleLine(true);
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT);
        searchInput.setHint("Tìm nội dung / mã / nhà thầu");
        searchInput.setHintTextColor(Color.parseColor("#8CA0A7"));
        searchInput.setTextColor(UiHelper.COLOR_INK);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        searchInput.setPadding(UiHelper.dp(this, 12), 0, UiHelper.dp(this, 12), 0);
        searchInput.setText(searchQuery);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                searchQuery = s.toString();
                renderDefectList();
            }
        });
        LinearLayout.LayoutParams sqLp = new LinearLayout.LayoutParams(0, UiHelper.dp(this, 48), 1.25f);
        sqLp.rightMargin = UiHelper.dp(this, 8);
        filterRow.addView(searchInput, sqLp);

        filterSpinner = makeStyledSpinner();
        ArrayAdapter<String> fAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, FILTER_LABELS);
        fAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        filterSpinner.setAdapter(fAdapter);
        filterSpinner.setSelection(indexOfFilter(currentFilter));
        filterSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (suppressSpinners) {
                    return;
                }
                currentFilter = FILTER_VALUES[position];
                renderDefectList();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        filterRow.addView(filterSpinner, new LinearLayout.LayoutParams(0, UiHelper.dp(this, 48), 1f));
        body.addView(filterRow, frLp);

        // Defect items container
        itemsContainer = new LinearLayout(this);
        itemsContainer.setOrientation(LinearLayout.VERTICAL);
        body.addView(itemsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Card: Export & Share
        LinearLayout exportCard = UiHelper.makeCard(this);
        TextView expTitle = UiHelper.makeSectionTitle(this, "Xuất báo cáo & Chia sẻ");
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        etLp.bottomMargin = UiHelper.dp(this, 10);
        exportCard.addView(expTitle, etLp);

        exportCard.addView(UiHelper.makeLabel(this, "Phạm vi xuất"));
        scopeSpinner = makeStyledSpinner();
        ArrayAdapter<String> sAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, SCOPE_LABELS);
        sAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        scopeSpinner.setAdapter(sAdapter);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(this, 48));
        scLp.bottomMargin = UiHelper.dp(this, 12);
        exportCard.addView(scopeSpinner, scLp);

        LinearLayout row1 = makeTwoColRow();
        Button pdfBtn = UiHelper.makePrimaryButton(this, "Xuất PDF");
        pdfBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportReport("pdf");
            }
        });
        Button xlsxBtn = UiHelper.makeSoftButton(this, "Excel (.xlsx)");
        xlsxBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportReport("xlsx");
            }
        });
        addWeighted(row1, pdfBtn, true);
        addWeighted(row1, xlsxBtn, false);
        exportCard.addView(row1);

        LinearLayout row2 = makeTwoColRow();
        Button htmlBtn = UiHelper.makeSecondaryButton(this, "HTML");
        htmlBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportReport("html");
            }
        });
        Button zipBtn = UiHelper.makeSecondaryButton(this, "ZIP");
        zipBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportReport("zip");
            }
        });
        addWeighted(row2, htmlBtn, true);
        addWeighted(row2, zipBtn, false);
        exportCard.addView(row2);

        Button printBtn = UiHelper.makeSecondaryButton(this, "In PDF");
        printBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                printReport();
            }
        });
        exportCard.addView(printBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView expHint = UiHelper.makeHint(this, "Báo cáo gồm nội dung lỗi, ảnh hiện trạng, ảnh tái kiểm, nhà thầu và kết quả (khổ A4 ngang).");
        LinearLayout.LayoutParams ehLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ehLp.topMargin = UiHelper.dp(this, 8);
        exportCard.addView(expHint, ehLp);
        body.addView(exportCard);

        // Quick backup/restore card
        LinearLayout backupCard = UiHelper.makeCard(this);
        TextView bkTitle = UiHelper.makeSectionTitle(this, "Sao lưu & Khôi phục");
        LinearLayout.LayoutParams btLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btLp.bottomMargin = UiHelper.dp(this, 10);
        backupCard.addView(bkTitle, btLp);

        LinearLayout bkRow = makeTwoColRow();
        Button bkExportBtn = UiHelper.makeSecondaryButton(this, "Sao lưu JSON");
        bkExportBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchExportBackup();
            }
        });
        Button bkRestoreBtn = UiHelper.makeSecondaryButton(this, "Khôi phục JSON");
        bkRestoreBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchRestoreBackup();
            }
        });
        addWeighted(bkRow, bkExportBtn, true);
        addWeighted(bkRow, bkRestoreBtn, false);
        backupCard.addView(bkRow);

        TextView openSettingsLink = UiHelper.makeTextLink(this, "Mở Cài đặt ứng dụng & Cập nhật →", UiHelper.COLOR_PRIMARY);
        openSettingsLink.setGravity(Gravity.CENTER);
        openSettingsLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                app.flushNow();
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        backupCard.addView(openSettingsLink);
        body.addView(backupCard);

        // Footer
        TextView footer = new TextView(this);
        footer.setText(R.string.footer_note);
        footer.setTextColor(UiHelper.COLOR_MUTED);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 4), UiHelper.dp(this, 8), UiHelper.dp(this, 12));
        body.addView(footer);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        EdgeToEdgeHelper.apply(this, root, header, scroll);

        setupSpinnerListeners();
    }

    private void setupSpinnerListeners() {
        projectSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (suppressSpinners) {
                    return;
                }
                Model.AppState st = app.getState();
                if (position >= 0 && position < st.projects.size()) {
                    Model.Project p = st.projects.get(position);
                    if (!p.id.equals(st.projectId)) {
                        app.flushNow();
                        st.projectId = p.id;
                        if (!p.rooms.isEmpty()) {
                            st.roomId = p.rooms.get(0).id;
                        }
                        if (!app.isReadOnly()) {
                            app.scheduleSave();
                        }
                        refreshAll();
                    }
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        roomSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (suppressSpinners) {
                    return;
                }
                Model.AppState st = app.getState();
                Model.Project p = Model.currentProject(st);
                if (p != null && position >= 0 && position < p.rooms.size()) {
                    Model.Room r = p.rooms.get(position);
                    if (!r.id.equals(st.roomId)) {
                        app.flushNow();
                        st.roomId = r.id;
                        if (!app.isReadOnly()) {
                            app.scheduleSave();
                        }
                        refreshRoomDependentViews();
                    }
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void refreshAll() {
        updateBanner();
        Model.AppState st = app.getState();
        Model.Project curProj = Model.currentProject(st);
        Model.Room curRoom = Model.currentRoom(st);

        suppressSpinners = true;
        List<String> projNames = new ArrayList<String>();
        int projIdx = 0;
        for (int i = 0; i < st.projects.size(); i++) {
            Model.Project p = st.projects.get(i);
            projNames.add(p.name != null ? p.name : "Dự án");
            if (curProj != null && p.id.equals(curProj.id)) {
                projIdx = i;
            }
        }
        ArrayAdapter<String> pAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, projNames);
        pAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        projectSpinner.setAdapter(pAdapter);
        if (!projNames.isEmpty()) {
            projectSpinner.setSelection(projIdx, false);
        }

        List<String> roomNames = new ArrayList<String>();
        int roomIdx = 0;
        if (curProj != null) {
            for (int i = 0; i < curProj.rooms.size(); i++) {
                Model.Room r = curProj.rooms.get(i);
                roomNames.add(r.name != null ? r.name : "Khu vực");
                if (curRoom != null && r.id.equals(curRoom.id)) {
                    roomIdx = i;
                }
            }
        }
        ArrayAdapter<String> rAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, roomNames);
        rAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        roomSpinner.setAdapter(rAdapter);
        if (!roomNames.isEmpty()) {
            roomSpinner.setSelection(roomIdx, false);
        }

        filterSpinner.setSelection(indexOfFilter(currentFilter), false);
        suppressSpinners = false;

        refreshRoomDependentViews();
        onSaveStateChanged(app.getSaveStatus(), app.getSaveMessage());
    }

    private void refreshRoomDependentViews() {
        Model.Room room = Model.currentRoom(app.getState());
        dateValueView.setText(room != null && room.date != null ? room.date : Model.today());

        suppressDraftWatcher = true;
        String draft = room != null && room.draft != null ? room.draft : "";
        if (!draft.equals(draftInput.getText().toString())) {
            draftInput.setText(draft);
        }
        suppressDraftWatcher = false;

        renderSummary(room);
        renderDefectList();
    }

    private void updateBanner() {
        JsonStore.LoadResult lr = app.getLoadResult();
        if (app.isReadOnly()) {
            bannerCard.setBackgroundResource(R.drawable.bg_error_banner);
            bannerText.setTextColor(UiHelper.COLOR_DANGER);
            bannerDetailBtn.setTextColor(UiHelper.COLOR_DANGER);
            bannerText.setText("Chế độ chỉ xem: không thể lưu dữ liệu.");
            bannerCard.setVisibility(View.VISIBLE);
        } else if (lr != null && lr.recoveredFromBackup) {
            bannerCard.setBackgroundResource(R.drawable.bg_warn_banner);
            bannerText.setTextColor(UiHelper.COLOR_WARN_TEXT);
            bannerDetailBtn.setTextColor(UiHelper.COLOR_WARN_TEXT);
            bannerText.setText("Đã khôi phục tự động từ bản sao lưu dự phòng.");
            bannerCard.setVisibility(View.VISIBLE);
        } else {
            bannerCard.setVisibility(View.GONE);
        }
    }

    private void renderSummary(Model.Room room) {
        Model.Stats stats = Model.computeStats(room);
        statTotal.setText(String.valueOf(stats.total));
        statPictured.setText(String.valueOf(stats.pictured));
        statDone.setText(String.valueOf(stats.done));
        statPassed.setText(String.valueOf(stats.passed));
        int pct = stats.progressPercent();
        progressBar.setProgress(pct);
        progressText.setText(pct + "%");
    }

    private void renderDefectList() {
        itemsContainer.removeAllViews();
        final Model.AppState st = app.getState();
        final Model.Project proj = Model.currentProject(st);
        final Model.Room room = Model.currentRoom(st);
        if (room == null) {
            listCountTag.setText("0 lỗi");
            return;
        }
        List<Model.DefectItem> filtered = Model.filterItems(room, searchQuery, currentFilter);
        int total = room.items != null ? room.items.size() : 0;
        if (filtered.size() == total) {
            listCountTag.setText(total + " lỗi");
        } else {
            listCountTag.setText(filtered.size() + " / " + total);
        }

        if (filtered.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setBackgroundResource(R.drawable.bg_empty);
            empty.setGravity(Gravity.CENTER);
            empty.setTextColor(UiHelper.COLOR_MUTED);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            empty.setLineSpacing(UiHelper.dp(this, 3), 1.0f);
            int p = UiHelper.dp(this, 24);
            empty.setPadding(p, p, p, p);
            empty.setText(total == 0
                    ? "Chưa có lỗi nào trong khu vực này.\nHãy nhập danh sách lỗi ở phía trên."
                    : "Không tìm thấy lỗi phù hợp bộ lọc hiện tại.");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = UiHelper.dp(this, 16);
            itemsContainer.addView(empty, lp);
            return;
        }

        for (final Model.DefectItem item : filtered) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_card);
            int pad = UiHelper.dp(this, 14);
            card.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = UiHelper.dp(this, 10);
            card.setLayoutParams(lp);
            card.setClickable(true);
            card.setFocusable(true);
            card.setForeground(getDrawableSelectable());
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    app.flushNow();
                    Intent it = new Intent(MainActivity.this, ItemActivity.class);
                    it.putExtra(ItemActivity.EXTRA_PROJECT_ID, proj != null ? proj.id : "");
                    it.putExtra(ItemActivity.EXTRA_ROOM_ID, room.id);
                    it.putExtra(ItemActivity.EXTRA_ITEM_ID, item.id);
                    startActivity(it);
                }
            });

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView codeTv = new TextView(this);
            codeTv.setText(item.code());
            codeTv.setTextColor(UiHelper.COLOR_PRIMARY);
            codeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            codeTv.setTypeface(Typeface.DEFAULT_BOLD);
            codeTv.setLetterSpacing(0.04f);
            topRow.addView(codeTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView badge = new TextView(this);
            UiHelper.styleStatusBadge(badge, item.status);
            topRow.addView(badge);
            card.addView(topRow);

            TextView descTv = new TextView(this);
            descTv.setText(item.text != null ? item.text : "");
            descTv.setTextColor(UiHelper.COLOR_INK);
            descTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
            descTv.setTypeface(Typeface.DEFAULT_BOLD);
            descTv.setMaxLines(3);
            descTv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dLp.topMargin = UiHelper.dp(this, 8);
            card.addView(descTv, dLp);

            int bCount = item.before != null ? item.before.size() : 0;
            int aCount = item.after != null ? item.after.size() : 0;
            StringBuilder meta = new StringBuilder();
            if (item.contractor != null && !item.contractor.trim().isEmpty()) {
                meta.append(item.contractor.trim()).append("  ·  ");
            }
            if (bCount == 0 && aCount == 0) {
                meta.append("Chưa có ảnh");
            } else {
                meta.append("Hiện trạng: ").append(bCount).append(" ảnh  ·  Tái kiểm: ").append(aCount).append(" ảnh");
            }

            TextView metaTv = new TextView(this);
            metaTv.setText(meta.toString());
            metaTv.setTextColor(UiHelper.COLOR_MUTED);
            metaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            metaTv.setSingleLine(true);
            metaTv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mLp.topMargin = UiHelper.dp(this, 6);
            card.addView(metaTv, mLp);

            itemsContainer.addView(card);
        }
    }

    private android.graphics.drawable.Drawable getDrawableSelectable() {
        TypedValue outValue = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
        return getResources().getDrawable(outValue.resourceId, getTheme());
    }

    private void handleAddLines() {
        if (app.isReadOnly()) {
            UiHelper.toast(this, "Chế độ chỉ xem – không thể thêm lỗi.");
            return;
        }
        Model.Room room = Model.currentRoom(app.getState());
        if (room == null) {
            return;
        }
        String raw = draftInput.getText().toString();
        int added = Model.addLines(room, raw);
        if (added <= 0) {
            UiHelper.toast(this, "Hãy nhập ít nhất một dòng lỗi.");
            return;
        }
        searchQuery = "";
        currentFilter = "all";
        searchInput.setText("");
        suppressSpinners = true;
        filterSpinner.setSelection(0, false);
        suppressSpinners = false;

        try {
            app.saveImmediateAndDeletePhotos(Collections.<String>emptyList());
            UiHelper.toast(this, "Đã thêm " + added + " lỗi.");
        } catch (IOException e) {
            UiHelper.toast(this, "Lỗi khi lưu: " + e.getMessage());
        }
        refreshRoomDependentViews();
    }

    private void promptAddProject() {
        if (app.isReadOnly()) {
            UiHelper.toast(this, "Chế độ chỉ xem – không thể thêm dự án.");
            return;
        }
        showTextInputDialog("Thêm dự án mới", "Tên dự án", "", "Thêm", new TextPickedListener() {
            @Override
            public void onTextPicked(String text) {
                String name = text.trim();
                if (name.isEmpty()) {
                    UiHelper.toast(MainActivity.this, "Tên dự án không được để trống.");
                    return;
                }
                Model.AppState st = app.getState();
                Model.Project p = Model.makeProject(name);
                st.projects.add(p);
                st.projectId = p.id;
                st.roomId = p.rooms.get(0).id;
                try {
                    app.saveImmediateAndDeletePhotos(Collections.<String>emptyList());
                } catch (IOException e) {
                    UiHelper.toast(MainActivity.this, "Lỗi khi lưu: " + e.getMessage());
                }
                refreshAll();
            }
        });
    }

    private void promptRenameProject() {
        if (app.isReadOnly()) {
            UiHelper.toast(this, "Chế độ chỉ xem – không thể đổi tên.");
            return;
        }
        final Model.Project p = Model.currentProject(app.getState());
        if (p == null) {
            return;
        }
        showTextInputDialog("Đổi tên dự án", "Tên dự án", p.name, "Lưu", new TextPickedListener() {
            @Override
            public void onTextPicked(String text) {
                String name = text.trim();
                if (name.isEmpty()) {
                    UiHelper.toast(MainActivity.this, "Tên dự án không được để trống.");
                    return;
                }
                p.name = name;
                try {
                    app.saveImmediateAndDeletePhotos(Collections.<String>emptyList());
                } catch (IOException e) {
                    UiHelper.toast(MainActivity.this, "Lỗi khi lưu: " + e.getMessage());
                }
                refreshAll();
            }
        });
    }

    private void confirmDeleteProject() {
        if (app.isReadOnly()) {
            UiHelper.toast(this, "Chế độ chỉ xem – không thể xóa.");
            return;
        }
        final Model.AppState st = app.getState();
        if (st.projects.size() <= 1) {
            UiHelper.toast(this, "Không thể xóa dự án cuối cùng.");
            return;
        }
        final Model.Project p = Model.currentProject(st);
        if (p == null) {
            return;
        }
        int roomCount = p.rooms.size();
        int itemCount = 0;
        final List<String> removedPhotos = new ArrayList<String>();
        for (Model.Room r : p.rooms) {
            itemCount += r.items.size();
            collectRoomPhotos(r, removedPhotos);
        }
        new AlertDialog.Builder(this)
                .setTitle("Xóa dự án?")
                .setMessage("Bạn có chắc muốn xóa dự án \"" + p.name + "\" gồm " + roomCount + " khu vực và " + itemCount + " lỗi? Dữ liệu ảnh liên quan cũng sẽ bị xóa.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        st.projects.remove(p);
                        Model.Project next = st.projects.get(0);
                        st.projectId = next.id;
                        st.roomId = !next.rooms.isEmpty() ? next.rooms.get(0).id : "";
                        try {
                            app.saveImmediateAndDeletePhotos(removedPhotos);
                            UiHelper.toast(MainActivity.this, "Đã xóa dự án.");
                        } catch (IOException e) {
                            UiHelper.toast(MainActivity.this, "Lỗi khi xóa: " + e.getMessage());
                        }
                        refreshAll();
                    }
                })
                .show();
    }

    private void promptAddRoom() {
        if (app.isReadOnly()) {
            UiHelper.toast(this, "Chế độ chỉ xem – không thể thêm khu vực.");
            return;
        }
        final Model.Project p = Model.currentProject(app.getState());
        if (p == null) {
            return;
        }
        showTextInputDialog("Thêm khu vực mới", "Tên tầng / phòng / khu vực", "", "Thêm", new TextPickedListener() {
            @Override
            public void onTextPicked(String text) {
                String name = text.trim();
                if (name.isEmpty()) {
                    UiHelper.toast(MainActivity.this, "Tên khu vực không được để trống.");
                    return;
                }
                Model.Room r = Model.makeRoom(name);
                p.rooms.add(r);
                app.getState().roomId = r.id;
                try {
                    app.saveImmediateAndDeletePhotos(Collections.<String>emptyList());
                } catch (IOException e) {
                    UiHelper.toast(MainActivity.this, "Lỗi khi lưu: " + e.getMessage());
                }
                refreshAll();
            }
        });
    }

    private void promptRenameRoom() {
        if (app.isReadOnly()) {
            UiHelper.toast(this, "Chế độ chỉ xem – không thể đổi tên.");
            return;
        }
        final Model.Room r = Model.currentRoom(app.getState());
        if (r == null) {
            return;
        }
        showTextInputDialog("Đổi tên khu vực", "Tên tầng / phòng / khu vực", r.name, "Lưu", new TextPickedListener() {
            @Override
            public void onTextPicked(String text) {
                String name = text.trim();
                if (name.isEmpty()) {
                    UiHelper.toast(MainActivity.this, "Tên khu vực không được để trống.");
                    return;
                }
                r.name = name;
                try {
                    app.saveImmediateAndDeletePhotos(Collections.<String>emptyList());
                } catch (IOException e) {
                    UiHelper.toast(MainActivity.this, "Lỗi khi lưu: " + e.getMessage());
                }
                refreshAll();
            }
        });
    }

    private void confirmDeleteRoom() {
        if (app.isReadOnly()) {
            UiHelper.toast(this, "Chế độ chỉ xem – không thể xóa.");
            return;
        }
        final Model.Project p = Model.currentProject(app.getState());
        if (p == null) {
            return;
        }
        if (p.rooms.size() <= 1) {
            UiHelper.toast(this, "Không thể xóa khu vực cuối cùng của dự án.");
            return;
        }
        final Model.Room r = Model.currentRoom(app.getState());
        if (r == null) {
            return;
        }
        final List<String> removedPhotos = new ArrayList<String>();
        collectRoomPhotos(r, removedPhotos);
        new AlertDialog.Builder(this)
                .setTitle("Xóa khu vực?")
                .setMessage("Bạn có chắc muốn xóa khu vực \"" + r.name + "\" gồm " + r.items.size() + " lỗi?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        p.rooms.remove(r);
                        app.getState().roomId = p.rooms.get(0).id;
                        try {
                            app.saveImmediateAndDeletePhotos(removedPhotos);
                            UiHelper.toast(MainActivity.this, "Đã xóa khu vực.");
                        } catch (IOException e) {
                            UiHelper.toast(MainActivity.this, "Lỗi khi xóa: " + e.getMessage());
                        }
                        refreshAll();
                    }
                })
                .show();
    }

    private static void collectRoomPhotos(Model.Room r, Collection<String> out) {
        if (r == null || r.items == null) {
            return;
        }
        for (Model.DefectItem item : r.items) {
            if (item.before != null) {
                for (Model.PhotoRef pr : item.before) {
                    if (pr != null && pr.file != null) {
                        out.add(pr.file);
                    }
                }
            }
            if (item.after != null) {
                for (Model.PhotoRef pr : item.after) {
                    if (pr != null && pr.file != null) {
                        out.add(pr.file);
                    }
                }
            }
        }
    }

    private String selectedScope() {
        int pos = scopeSpinner.getSelectedItemPosition();
        if (pos >= 0 && pos < SCOPE_VALUES.length) {
            return SCOPE_VALUES[pos];
        }
        return "room";
    }

    private void exportReport(final String ext) {
        app.flushNow();
        final Model.AppState snapshot = Model.deepCopy(app.getState());
        final String scope = selectedScope();
        final String q = searchQuery;
        final String flt = currentFilter;
        final File photosDir = app.getStore().getPhotosDir();
        final File shareDir = ShareProvider.getShareDir(this);

        final Dialog busy = UiHelper.showBusyDialog(this, "Đang tạo báo cáo " + ext.toUpperCase() + "…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                File outFile = null;
                Exception error = null;
                try {
                    ReportHtml.ScopeData data = ReportHtml.buildScope(snapshot, scope, q, flt);
                    outFile = FileNaming.nextReportFile(shareDir, Model.today(), ext);
                    if ("pdf".equals(ext)) {
                        PdfExporter.generate(data, photosDir, outFile);
                    } else if ("xlsx".equals(ext)) {
                        ReportXlsx.generate(data, photosDir, outFile);
                    } else if ("html".equals(ext)) {
                        String html = ReportHtml.generate(data, photosDir);
                        FileOutputStream fos = new FileOutputStream(outFile);
                        try {
                            fos.write(html.getBytes("UTF-8"));
                            fos.flush();
                        } finally {
                            fos.close();
                        }
                    } else if ("zip".equals(ext)) {
                        ReportZip.generate(data, photosDir, outFile);
                    }
                } catch (Exception e) {
                    error = e;
                }

                final File finalFile = outFile;
                final Exception finalErr = error;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        UiHelper.safeDismiss(MainActivity.this, busy);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (finalErr != null || finalFile == null) {
                            String msg = finalErr != null && finalErr.getMessage() != null
                                    ? finalErr.getMessage()
                                    : "Không thể tạo tệp báo cáo.";
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("Lỗi xuất báo cáo")
                                    .setMessage(msg)
                                    .setPositiveButton("Đóng", null)
                                    .show();
                            return;
                        }
                        String sizeStr = DefectApp.formatBytes(finalFile.length());
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Đã xuất báo cáo")
                                .setMessage("Tệp: " + finalFile.getName() + "\nDung lượng: " + sizeStr)
                                .setNeutralButton("Đóng", null)
                                .setNegativeButton("Mở tệp", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        UiHelper.openFile(MainActivity.this, finalFile);
                                    }
                                })
                                .setPositiveButton("Chia sẻ", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        UiHelper.shareFile(MainActivity.this, finalFile, "Chia sẻ báo cáo");
                                    }
                                })
                                .show();
                    }
                });
            }
        }).start();
    }

    private void printReport() {
        app.flushNow();
        Model.AppState snapshot = Model.deepCopy(app.getState());
        ReportHtml.ScopeData data = ReportHtml.buildScope(snapshot, selectedScope(), searchQuery, currentFilter);
        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (pm == null) {
            UiHelper.toast(this, "Thiết bị không hỗ trợ dịch vụ in.");
            return;
        }
        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build();
        String jobName = "Defect-list-" + Model.today();
        pm.print(jobName, PdfExporter.createPrintAdapter(this, data, app.getStore().getPhotosDir()), attrs);
    }

    private void launchExportBackup() {
        app.flushNow();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "Defect-list-backup-" + Model.today() + ".json");
        try {
            startActivityForResult(intent, REQ_EXPORT_BACKUP);
        } catch (Exception e) {
            UiHelper.toast(this, "Không thể mở hộp thoại lưu tệp.");
        }
    }

    private void launchRestoreBackup() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "*/*"});
        try {
            startActivityForResult(intent, REQ_RESTORE_BACKUP);
        } catch (Exception e) {
            UiHelper.toast(this, "Không thể mở trình chọn tệp.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        final Uri uri = data.getData();
        if (requestCode == REQ_EXPORT_BACKUP) {
            handleExportBackupUri(uri);
        } else if (requestCode == REQ_RESTORE_BACKUP) {
            handleRestoreBackupUri(uri);
        }
    }

    private void handleExportBackupUri(final Uri uri) {
        final Model.AppState snapshot = Model.deepCopy(app.getState());
        final File photosDir = app.getStore().getPhotosDir();
        final Dialog busy = UiHelper.showBusyDialog(this, "Đang tạo bản sao lưu JSON…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                Exception err = null;
                try {
                    String json = Backup.exportJsonV1(snapshot, photosDir);
                    UiHelper.writeUtf8ToUri(MainActivity.this, uri, json);
                } catch (Exception e) {
                    err = e;
                }
                final Exception finalErr = err;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        UiHelper.safeDismiss(MainActivity.this, busy);
                        if (finalErr != null) {
                            UiHelper.toast(MainActivity.this, "Lỗi sao lưu: " + finalErr.getMessage());
                        } else {
                            UiHelper.toast(MainActivity.this, "Đã lưu bản sao lưu JSON thành công.");
                        }
                    }
                });
            }
        }).start();
    }

    private void handleRestoreBackupUri(final Uri uri) {
        final Dialog busy = UiHelper.showBusyDialog(this, "Đang kiểm tra tệp sao lưu…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                String json = null;
                String summary = null;
                Exception err = null;
                try {
                    json = UiHelper.readUtf8FromUri(MainActivity.this, uri);
                    Map<String, Object> parsed = Backup.validateRawV1(json);
                    summary = SettingsActivity.summarizeValidatedBackup(parsed);
                } catch (Exception e) {
                    err = e;
                }
                final String finalJson = json;
                final String finalSummary = summary;
                final Exception finalErr = err;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        UiHelper.safeDismiss(MainActivity.this, busy);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (finalErr != null || finalJson == null) {
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("Tệp sao lưu không hợp lệ")
                                    .setMessage(finalErr != null && finalErr.getMessage() != null ? finalErr.getMessage() : "Không thể đọc tệp.")
                                    .setPositiveButton("Đóng", null)
                                    .show();
                            return;
                        }
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Xác nhận khôi phục?")
                                .setMessage(finalSummary + "\n\nỨng dụng sẽ tự lưu một bản dự phòng của dữ liệu hiện tại trước khi thay thế.")
                                .setNegativeButton("Hủy", null)
                                .setPositiveButton("Khôi phục", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        runRestoreConfirmed(finalJson);
                                    }
                                })
                                .show();
                    }
                });
            }
        }).start();
    }

    private void runRestoreConfirmed(final String jsonText) {
        final Dialog busy = UiHelper.showBusyDialog(this, "Đang khôi phục dữ liệu và ảnh…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                Backup.RestoreResult result = null;
                Exception err = null;
                try {
                    File backupDir = new File(getFilesDir(), "backups");
                    result = Backup.restoreFromJsonV1(jsonText, app.getStore(), backupDir);
                } catch (Exception e) {
                    err = e;
                }
                final Backup.RestoreResult finalRes = result;
                final Exception finalErr = err;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        UiHelper.safeDismiss(MainActivity.this, busy);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (finalErr != null || finalRes == null) {
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("Lỗi khôi phục")
                                    .setMessage(finalErr != null && finalErr.getMessage() != null ? finalErr.getMessage() : "Không thể khôi phục.")
                                    .setPositiveButton("Đóng", null)
                                    .show();
                            return;
                        }
                        app.notifyStateReplaced(finalRes.state);
                        refreshAll();
                        String prev = finalRes.preRestoreBackupFile != null
                                ? finalRes.preRestoreBackupFile.getAbsolutePath()
                                : "(không có dữ liệu trước đó)";
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Khôi phục thành công")
                                .setMessage("Đã khôi phục " + finalRes.restoredPhotos + " ảnh.\nBản sao lưu trước đó: " + prev)
                                .setPositiveButton("Đóng", null)
                                .show();
                    }
                });
            }
        }).start();
    }

    private TextView addStatTile(LinearLayout parent, String label, int valueColor, boolean leftGap) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setBackgroundResource(R.drawable.bg_stat);
        tile.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 10), UiHelper.dp(this, 8), UiHelper.dp(this, 10));
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (leftGap) {
            lp.leftMargin = UiHelper.dp(this, 6);
        }

        TextView num = new TextView(this);
        num.setText("0");
        num.setTextColor(valueColor);
        num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        num.setTypeface(Typeface.DEFAULT_BOLD);
        tile.addView(num);

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(UiHelper.COLOR_MUTED);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lbl.setGravity(Gravity.CENTER);
        lbl.setMaxLines(1);
        lbl.setEllipsize(TextUtils.TruncateAt.END);
        tile.addView(lbl);

        parent.addView(tile, lp);
        return num;
    }

    private Spinner makeStyledSpinner() {
        Spinner s = new Spinner(this);
        s.setBackgroundResource(R.drawable.bg_spinner);
        s.setPadding(UiHelper.dp(this, 10), 0, UiHelper.dp(this, 30), 0);
        return s;
    }

    private TextView makeTag(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#526D76"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setBackgroundResource(R.drawable.bg_tag);
        tv.setPadding(UiHelper.dp(this, 8), UiHelper.dp(this, 4), UiHelper.dp(this, 8), UiHelper.dp(this, 4));
        return tv;
    }

    private LinearLayout makeTwoColRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiHelper.dp(this, 8);
        row.setLayoutParams(lp);
        return row;
    }

    private void addWeighted(LinearLayout row, View child, boolean rightGap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (rightGap) {
            lp.rightMargin = UiHelper.dp(this, 8);
        }
        row.addView(child, lp);
    }

    private static int indexOfFilter(String value) {
        for (int i = 0; i < FILTER_VALUES.length; i++) {
            if (FILTER_VALUES[i].equals(value)) {
                return i;
            }
        }
        return 0;
    }

    private interface TextPickedListener {
        void onTextPicked(String text);
    }

    private void showTextInputDialog(String title, String hint, String initial, String positiveText, final TextPickedListener listener) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(UiHelper.dp(this, 20), UiHelper.dp(this, 12), UiHelper.dp(this, 20), UiHelper.dp(this, 4));

        final EditText input = new EditText(this);
        input.setHint(hint);
        input.setText(initial != null ? initial : "");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSelection(input.getText().length());
        container.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(container)
                .setNegativeButton("Hủy", null)
                .setPositiveButton(positiveText, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        listener.onTextPicked(input.getText().toString());
                    }
                })
                .show();
    }
}
