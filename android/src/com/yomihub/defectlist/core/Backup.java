package com.yomihub.defectlist.core;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Backup export, strict schema validation, and safe transactional restore for
 * web-compatible JSON v1 backups (with embedded base64 photo data URLs).
 */
public final class Backup {

    public static final Pattern DATA_URL_PATTERN = Pattern.compile("^data:image/(jpeg|png|webp);base64,");

    public static class RestoreResult {
        public Model.AppState state;
        public File preRestoreBackupFile;
        public int restoredPhotos;
    }

    private static class PendingPhoto {
        final String fileName;
        final byte[] bytes;

        PendingPhoto(String fileName, byte[] bytes) {
            this.fileName = fileName;
            this.bytes = bytes;
        }
    }

    private Backup() {
    }

    public static String exportJsonV1(Model.AppState state, File photosDir) throws IOException {
        if (state == null) {
            throw new IllegalArgumentException("Trạng thái cần sao lưu không được null");
        }
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("version", Long.valueOf(1L));

        List<Object> projectsList = new ArrayList<Object>();
        if (state.projects != null) {
            for (Model.Project p : state.projects) {
                Map<String, Object> pm = new LinkedHashMap<String, Object>();
                pm.put("id", p.id);
                pm.put("name", safe(p.name));
                List<Object> roomsList = new ArrayList<Object>();
                if (p.rooms != null) {
                    for (Model.Room r : p.rooms) {
                        Map<String, Object> rm = new LinkedHashMap<String, Object>();
                        rm.put("id", r.id);
                        rm.put("name", safe(r.name));
                        rm.put("date", safe(r.date));
                        rm.put("draft", safe(r.draft));
                        rm.put("next", Long.valueOf(r.next));
                        List<Object> itemsList = new ArrayList<Object>();
                        if (r.items != null) {
                            for (Model.DefectItem item : r.items) {
                                Map<String, Object> im = new LinkedHashMap<String, Object>();
                                im.put("id", item.id);
                                im.put("number", Long.valueOf(item.number));
                                im.put("text", safe(item.text));
                                im.put("status", safe(item.status));
                                im.put("contractor", safe(item.contractor));
                                im.put("note", safe(item.note));
                                im.put("before", encodePhotoList(item.before, photosDir));
                                im.put("after", encodePhotoList(item.after, photosDir));
                                im.put("reviewDate", safe(item.reviewDate));
                                itemsList.add(im);
                            }
                        }
                        rm.put("items", itemsList);
                        roomsList.add(rm);
                    }
                }
                pm.put("rooms", roomsList);
                projectsList.add(pm);
            }
        }
        root.put("projects", projectsList);

        Model.Project curP = Model.currentProject(state);
        Model.Room curR = Model.currentRoom(state);
        root.put("projectId", curP != null ? curP.id : safe(state.projectId));
        root.put("roomId", curR != null ? curR.id : safe(state.roomId));
        return MiniJson.stringify(root);
    }

    private static List<Object> encodePhotoList(List<Model.PhotoRef> refs, File photosDir) throws IOException {
        List<Object> out = new ArrayList<Object>();
        if (refs == null) {
            return out;
        }
        for (Model.PhotoRef ref : refs) {
            if (!JsonStore.isSafeBasename(ref.file)) {
                throw new IOException("Tên tệp ảnh không hợp lệ: " + ref.file);
            }
            File photoFile = new File(photosDir, ref.file);
            if (!photoFile.exists() || !photoFile.isFile()) {
                throw new IOException("Không tìm thấy tệp ảnh khi sao lưu: " + ref.file);
            }
            byte[] bytes = JsonStore.readBytesFile(photoFile);
            String subtype = ReportHtml.detectMimeSubtype(bytes, ref.file);
            String dataUrl = "data:image/" + subtype + ";base64," + Base64Util.encode(bytes);

            Map<String, Object> ph = new LinkedHashMap<String, Object>();
            ph.put("id", ref.id);
            ph.put("date", safe(ref.date));
            ph.put("data", dataUrl);
            out.add(ph);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> validateRawV1(String jsonText) {
        Object parsed = MiniJson.parse(jsonText);
        if (!(parsed instanceof Map)) {
            throw new IllegalArgumentException("Bản sao lưu phải là đối tượng JSON");
        }
        Map<String, Object> root = (Map<String, Object>) parsed;
        Object ver = root.get("version");
        if (!(ver instanceof Long) || ((Long) ver).longValue() != 1L) {
            throw new IllegalArgumentException("Phiên bản bản sao lưu phải là số nguyên 1");
        }
        Object projectsObj = root.get("projects");
        if (!(projectsObj instanceof List) || ((List<?>) projectsObj).isEmpty()) {
            throw new IllegalArgumentException("Bản sao lưu thiếu danh sách dự án hoặc danh sách rỗng");
        }

        Set<String> ids = new HashSet<String>();
        List<?> projects = (List<?>) projectsObj;
        for (int pi = 0; pi < projects.size(); pi++) {
            Map<String, Object> pm = JsonStore.requireMap(projects.get(pi), "Dự án #" + (pi + 1));
            JsonStore.requireUniqueId(pm, ids, "Mã dự án");
            JsonStore.requireString(pm, "name", "Tên dự án");

            Object roomsObj = pm.get("rooms");
            if (!(roomsObj instanceof List) || ((List<?>) roomsObj).isEmpty()) {
                throw new IllegalArgumentException("Dự án #" + (pi + 1) + " phải có ít nhất một khu vực");
            }
            List<?> rooms = (List<?>) roomsObj;
            for (int ri = 0; ri < rooms.size(); ri++) {
                Map<String, Object> rm = JsonStore.requireMap(rooms.get(ri), "Khu vực #" + (ri + 1));
                JsonStore.requireUniqueId(rm, ids, "Mã khu vực");
                JsonStore.requireString(rm, "name", "Tên khu vực");
                JsonStore.requireString(rm, "date", "Ngày kiểm tra");
                if (rm.containsKey("draft")) {
                    JsonStore.requireString(rm, "draft", "Bản nháp");
                }
                long nextVal = JsonStore.requireLong(rm, "next", "Chỉ số next");
                if (nextVal < 1L || nextVal > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException("Chỉ số next phải là số nguyên >= 1");
                }
                List<?> items = JsonStore.requireList(rm, "items", "Danh sách lỗi");
                for (int ii = 0; ii < items.size(); ii++) {
                    Map<String, Object> im = JsonStore.requireMap(items.get(ii), "Lỗi #" + (ii + 1));
                    JsonStore.requireUniqueId(im, ids, "Mã định danh lỗi");
                    long numVal = JsonStore.requireLong(im, "number", "Số thứ tự lỗi");
                    if (numVal < Integer.MIN_VALUE || numVal > Integer.MAX_VALUE) {
                        throw new IllegalArgumentException("Số thứ tự lỗi vượt phạm vi số nguyên");
                    }
                    String status = JsonStore.requireString(im, "status", "Trạng thái lỗi");
                    if (!Model.isValidStatus(status)) {
                        throw new IllegalArgumentException("Trạng thái lỗi không hợp lệ: " + status);
                    }
                    JsonStore.requireString(im, "text", "Nội dung lỗi");
                    JsonStore.requireString(im, "contractor", "Nhà thầu");
                    JsonStore.requireString(im, "note", "Ghi chú");
                    JsonStore.requireString(im, "reviewDate", "Ngày tái kiểm");

                    validateRawPhotoList(JsonStore.requireList(im, "before", "Ảnh hiện trạng"), ids);
                    validateRawPhotoList(JsonStore.requireList(im, "after", "Ảnh tái kiểm"), ids);
                }
            }
        }
        return root;
    }

    private static void validateRawPhotoList(List<?> photos, Set<String> ids) {
        for (int i = 0; i < photos.size(); i++) {
            Map<String, Object> ph = JsonStore.requireMap(photos.get(i), "Ảnh #" + (i + 1));
            JsonStore.requireUniqueId(ph, ids, "Mã ảnh");
            JsonStore.requireString(ph, "date", "Ngày ảnh");
            String data = JsonStore.requireString(ph, "data", "Dữ liệu ảnh");
            Matcher m = DATA_URL_PATTERN.matcher(data);
            if (!m.find()) {
                throw new IllegalArgumentException("Định dạng data URL ảnh không hợp lệ (chỉ nhận jpeg/png/webp base64)");
            }
            String b64 = data.substring(m.end());
            byte[] decoded = Base64Util.decode(b64);
            if (decoded.length == 0) {
                throw new IllegalArgumentException("Dữ liệu ảnh Base64 rỗng");
            }
        }
    }

    public static RestoreResult restoreFromJsonV1(String jsonText, JsonStore store, File backupDir)
            throws IOException {
        if (store == null) {
            throw new IllegalArgumentException("store không được null");
        }
        if (backupDir == null) {
            throw new IllegalArgumentException("backupDir không được null");
        }
        if (store.isReadOnly()) {
            throw new IllegalStateException("Chế độ chỉ xem");
        }

        // 1. Validate thoroughly before touching disk.
        Map<String, Object> root = validateRawV1(jsonText);

        File dataDir = store.getDataDir();
        File photosDir = store.getPhotosDir();
        if (!dataDir.exists() && !dataDir.mkdirs()) {
            throw new IOException("Không tạo được thư mục dữ liệu: " + dataDir.getAbsolutePath());
        }

        // 2. Decode all images into a temporary directory first.
        File tempDir = createUniqueTempDir(dataDir);
        List<PendingPhoto> pendingPhotos = new ArrayList<PendingPhoto>();
        Set<String> usedNames = new HashSet<String>();
        Set<String> existingPhotoNames = listExistingFileNames(photosDir);
        Model.AppState newState;
        try {
            newState = buildStateFromRaw(root, pendingPhotos, usedNames, existingPhotoNames);
            for (PendingPhoto pp : pendingPhotos) {
                JsonStore.writeBytesFile(new File(tempDir, pp.fileName), pp.bytes);
            }
        } catch (IOException e) {
            deleteRecursive(tempDir);
            throw e;
        } catch (RuntimeException e) {
            deleteRecursive(tempDir);
            throw e;
        }

        // 3. Save a pre-restore backup of current data into backupDir.
        Model.AppState currentState;
        Set<String> oldPhotoFiles;
        File preBackupFile;
        try {
            JsonStore.LoadResult currentLoad = store.load();
            if (currentLoad.readOnly) {
                throw new IllegalStateException("Không thể khôi phục khi dữ liệu hiện tại ở chế độ chỉ xem");
            }
            currentState = currentLoad.state;
            oldPhotoFiles = Model.collectPhotoFiles(currentState);
            if (!backupDir.exists() && !backupDir.mkdirs()) {
                throw new IOException("Không tạo được thư mục sao lưu: " + backupDir.getAbsolutePath());
            }
            preBackupFile = FileNaming.nextBackupFile(backupDir, Model.today());
            String currentBackupJson = exportJsonV1(currentState, photosDir);
            JsonStore.writeUtf8File(preBackupFile, currentBackupJson);
        } catch (IOException e) {
            deleteRecursive(tempDir);
            throw e;
        } catch (RuntimeException e) {
            deleteRecursive(tempDir);
            throw e;
        }

        // 4. Move new photos into photosDir (none collide with existingPhotoNames).
        if (!photosDir.exists() && !photosDir.mkdirs()) {
            deleteRecursive(tempDir);
            throw new IOException("Không tạo được thư mục ảnh: " + photosDir.getAbsolutePath());
        }
        List<File> installedFiles = new ArrayList<File>();
        try {
            for (PendingPhoto pp : pendingPhotos) {
                File src = new File(tempDir, pp.fileName);
                File dst = new File(photosDir, pp.fileName);
                if (!src.renameTo(dst)) {
                    byte[] data = JsonStore.readBytesFile(src);
                    JsonStore.writeBytesFile(dst, data);
                    src.delete();
                }
                installedFiles.add(dst);
            }

            // 5. Commit new state.json atomically.
            store.save(newState);
        } catch (IOException e) {
            for (File f : installedFiles) {
                f.delete();
            }
            deleteRecursive(tempDir);
            throw e;
        } catch (RuntimeException e) {
            for (File f : installedFiles) {
                f.delete();
            }
            deleteRecursive(tempDir);
            throw e;
        }

        // 6. Save succeeded: now remove old unreferenced photos and the temp dir.
        Set<String> newPhotoFiles = Model.collectPhotoFiles(newState);
        for (String oldName : oldPhotoFiles) {
            if (JsonStore.isSafeBasename(oldName) && !newPhotoFiles.contains(oldName)) {
                File f = new File(photosDir, oldName);
                if (f.exists() && f.isFile()) {
                    f.delete();
                }
            }
        }
        deleteRecursive(tempDir);

        RestoreResult result = new RestoreResult();
        result.state = newState;
        result.preRestoreBackupFile = preBackupFile;
        result.restoredPhotos = pendingPhotos.size();
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Model.AppState buildStateFromRaw(Map<String, Object> root,
                                                    List<PendingPhoto> pendingPhotos,
                                                    Set<String> usedNames,
                                                    Set<String> existingPhotoNames) {
        Model.AppState state = new Model.AppState();
        state.version = 1;
        List<?> projects = (List<?>) root.get("projects");
        for (int pi = 0; pi < projects.size(); pi++) {
            Map<String, Object> pm = (Map<String, Object>) projects.get(pi);
            Model.Project p = new Model.Project();
            p.id = (String) pm.get("id");
            p.name = (String) pm.get("name");
            List<?> rooms = (List<?>) pm.get("rooms");
            for (int ri = 0; ri < rooms.size(); ri++) {
                Map<String, Object> rm = (Map<String, Object>) rooms.get(ri);
                Model.Room r = new Model.Room();
                r.id = (String) rm.get("id");
                r.name = (String) rm.get("name");
                r.date = (String) rm.get("date");
                r.draft = rm.containsKey("draft") ? (String) rm.get("draft") : "";
                r.next = (int) ((Long) rm.get("next")).longValue();
                List<?> items = (List<?>) rm.get("items");
                for (int ii = 0; ii < items.size(); ii++) {
                    Map<String, Object> im = (Map<String, Object>) items.get(ii);
                    Model.DefectItem item = new Model.DefectItem();
                    item.id = (String) im.get("id");
                    item.number = (int) ((Long) im.get("number")).longValue();
                    item.text = (String) im.get("text");
                    item.status = (String) im.get("status");
                    item.contractor = (String) im.get("contractor");
                    item.note = (String) im.get("note");
                    item.reviewDate = (String) im.get("reviewDate");
                    item.before = decodePhotoList((List<?>) im.get("before"),
                            pendingPhotos, usedNames, existingPhotoNames);
                    item.after = decodePhotoList((List<?>) im.get("after"),
                            pendingPhotos, usedNames, existingPhotoNames);
                    r.items.add(item);
                }
                p.rooms.add(r);
            }
            state.projects.add(p);
        }

        Object pid = root.get("projectId");
        Object rid = root.get("roomId");
        state.projectId = pid instanceof String ? (String) pid : null;
        state.roomId = rid instanceof String ? (String) rid : null;
        Model.Project curP = Model.currentProject(state);
        Model.Room curR = Model.currentRoom(state);
        state.projectId = curP.id;
        state.roomId = curR.id;
        return state;
    }

    @SuppressWarnings("unchecked")
    private static List<Model.PhotoRef> decodePhotoList(List<?> rawList,
                                                        List<PendingPhoto> pendingPhotos,
                                                        Set<String> usedNames,
                                                        Set<String> existingPhotoNames) {
        List<Model.PhotoRef> out = new ArrayList<Model.PhotoRef>();
        for (int i = 0; i < rawList.size(); i++) {
            Map<String, Object> ph = (Map<String, Object>) rawList.get(i);
            String id = (String) ph.get("id");
            String date = (String) ph.get("date");
            String data = (String) ph.get("data");
            Matcher m = DATA_URL_PATTERN.matcher(data);
            if (!m.find()) {
                throw new IllegalArgumentException("Data URL ảnh không hợp lệ");
            }
            String subtype = m.group(1);
            String ext = ReportHtml.extensionForSubtype(subtype);
            byte[] bytes = Base64Util.decode(data.substring(m.end()));

            String base = Escaper.safeFilenamePart(id);
            String fileName = base + "." + ext;
            int n = 2;
            while (usedNames.contains(fileName) || existingPhotoNames.contains(fileName)) {
                fileName = base + "-" + n + "." + ext;
                n++;
            }
            usedNames.add(fileName);
            pendingPhotos.add(new PendingPhoto(fileName, bytes));
            out.add(new Model.PhotoRef(id, date, fileName));
        }
        return out;
    }

    private static File createUniqueTempDir(File dataDir) throws IOException {
        String ts = Model.timestampForFilename();
        File dir = new File(dataDir, "photos_restore_tmp_" + ts);
        int n = 2;
        while (dir.exists()) {
            dir = new File(dataDir, "photos_restore_tmp_" + ts + "_" + n);
            n++;
        }
        if (!dir.mkdirs()) {
            throw new IOException("Không tạo được thư mục tạm để khôi phục ảnh");
        }
        return dir;
    }

    private static Set<String> listExistingFileNames(File photosDir) {
        Set<String> set = new HashSet<String>();
        if (photosDir != null && photosDir.exists() && photosDir.isDirectory()) {
            File[] files = photosDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f != null) {
                        set.add(f.getName());
                    }
                }
            }
        }
        return set;
    }

    private static void deleteRecursive(File target) {
        if (target == null || !target.exists()) {
            return;
        }
        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children != null) {
                for (File c : children) {
                    deleteRecursive(c);
                }
            }
        }
        target.delete();
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
