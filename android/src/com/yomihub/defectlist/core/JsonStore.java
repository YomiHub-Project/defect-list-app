package com.yomihub.defectlist.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Atomic JSON file store for local app state (state.json, state.json.bak, photos/).
 * Designed for Android API 23+ and desktop JVM 8+.
 */
public class JsonStore {

    public static final Charset UTF_8 = Charset.forName("UTF-8");

    /**
     * Test hook to simulate a mid-write I/O failure on the next save().
     * Automatically resets to false when triggered.
     */
    public static volatile boolean failNextWriteForTest = false;

    public static class LoadResult {
        public Model.AppState state;
        public boolean readOnly;
        public boolean recoveredFromBackup;
        public String corruptBackupName;
        public String message;
    }

    private final File dataDir;
    private final File stateFile;
    private final File bakFile;
    private final File tmpFile;
    private final File photosDir;
    private boolean readOnly;

    public JsonStore(File dataDir) {
        if (dataDir == null) {
            throw new IllegalArgumentException("dataDir không được null");
        }
        this.dataDir = dataDir;
        this.stateFile = new File(dataDir, "state.json");
        this.bakFile = new File(dataDir, "state.json.bak");
        this.tmpFile = new File(dataDir, "state.json.tmp");
        this.photosDir = new File(dataDir, "photos");
        this.readOnly = false;
    }

    public File getDataDir() {
        return dataDir;
    }

    public File getPhotosDir() {
        return photosDir;
    }

    public File getStateFile() {
        return stateFile;
    }

    public File getBakFile() {
        return bakFile;
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    public synchronized LoadResult load() {
        LoadResult res = new LoadResult();
        boolean hasState = stateFile.exists();
        boolean hasBak = bakFile.exists();

        if (!hasState && !hasBak) {
            this.readOnly = false;
            res.state = Model.freshState();
            res.readOnly = false;
            res.recoveredFromBackup = false;
            return res;
        }

        if (hasState) {
            String raw;
            try {
                raw = readUtf8File(stateFile);
            } catch (IOException e) {
                // I/O error: NEVER rename or overwrite state.json.
                this.readOnly = true;
                res.state = Model.freshState();
                res.readOnly = true;
                res.message = "Không đọc được tệp dữ liệu state.json (" + e.getMessage()
                        + "). Ứng dụng đang chạy ở chế độ chỉ xem để bảo vệ dữ liệu.";
                return res;
            }

            try {
                res.state = parseAndValidateLocal(raw);
                this.readOnly = false;
                res.readOnly = false;
                return res;
            } catch (IllegalArgumentException corruptErr) {
                File corruptDest = uniqueCorruptFile();
                boolean renamed = stateFile.renameTo(corruptDest);
                res.corruptBackupName = renamed ? corruptDest.getName() : null;

                if (hasBak) {
                    try {
                        String bakRaw = readUtf8File(bakFile);
                        Model.AppState recovered = parseAndValidateLocal(bakRaw);
                        this.readOnly = false;
                        res.state = recovered;
                        res.readOnly = false;
                        res.recoveredFromBackup = true;
                        res.message = "Tệp state.json bị hỏng"
                                + (renamed ? " (đã đổi tên thành " + corruptDest.getName() + ")" : "")
                                + ". Đã khôi phục từ bản dự phòng state.json.bak.";
                        return res;
                    } catch (IOException bakIo) {
                        this.readOnly = true;
                        res.state = Model.freshState();
                        res.readOnly = true;
                        res.message = "Tệp state.json bị hỏng"
                                + (renamed ? " (đã lưu thành " + corruptDest.getName() + ")" : "")
                                + " và không đọc được state.json.bak. Ứng dụng đang chạy ở chế độ chỉ xem.";
                        return res;
                    } catch (IllegalArgumentException bakCorrupt) {
                        return startFresh(res, renamed);
                    }
                } else {
                    return startFresh(res, renamed);
                }
            }
        }

        // state.json missing, state.json.bak exists
        try {
            String bakRaw = readUtf8File(bakFile);
            Model.AppState recovered = parseAndValidateLocal(bakRaw);
            this.readOnly = false;
            res.state = recovered;
            res.readOnly = false;
            res.recoveredFromBackup = true;
            res.message = "Thiếu state.json. Đã khôi phục từ bản dự phòng state.json.bak.";
            return res;
        } catch (IOException e) {
            this.readOnly = true;
            res.state = Model.freshState();
            res.readOnly = true;
            res.message = "Thiếu state.json và không đọc được state.json.bak (" + e.getMessage()
                    + "). Chạy ở chế độ chỉ xem.";
            return res;
        } catch (IllegalArgumentException e) {
            return startFresh(res, true);
        }
    }

    public synchronized void save(Model.AppState state) throws IOException {
        if (this.readOnly) {
            throw new IllegalStateException("Chế độ chỉ xem");
        }
        if (state == null) {
            throw new IllegalArgumentException("Trạng thái cần lưu không được null");
        }
        if (!dataDir.exists() && !dataDir.mkdirs()) {
            throw new IOException("Không tạo được thư mục dữ liệu: " + dataDir.getAbsolutePath());
        }

        String json = stateToLocalJson(state);
        byte[] bytes = json.getBytes(UTF_8);

        FileOutputStream fos = new FileOutputStream(tmpFile, false);
        try {
            if (failNextWriteForTest) {
                failNextWriteForTest = false;
                int half = Math.max(1, bytes.length / 2);
                fos.write(bytes, 0, half);
                fos.flush();
                throw new IOException("Lỗi ghi dữ liệu giả lập giữa chừng");
            }
            fos.write(bytes);
            fos.flush();
            fos.getFD().sync();
        } finally {
            try {
                fos.close();
            } catch (IOException ignored) {
            }
        }

        boolean movedOldToBak = false;
        if (stateFile.exists()) {
            if (!stateFile.renameTo(bakFile)) {
                // Windows cannot rename over an existing file; remove old .bak while stateFile & tmpFile are intact.
                if (bakFile.exists() && !bakFile.delete()) {
                    throw new IOException("Không thể cập nhật bản dự phòng state.json.bak");
                }
                if (!stateFile.renameTo(bakFile)) {
                    throw new IOException("Không thể chuyển state.json sang state.json.bak");
                }
            }
            movedOldToBak = true;
        }

        if (!tmpFile.renameTo(stateFile)) {
            // Try removing existing stateFile if any (should already be moved).
            if (stateFile.exists()) {
                stateFile.delete();
            }
            if (!tmpFile.renameTo(stateFile)) {
                if (movedOldToBak && bakFile.exists() && !stateFile.exists()) {
                    bakFile.renameTo(stateFile);
                }
                throw new IOException("Không thể đổi tên state.json.tmp thành state.json");
            }
        }
    }

    public synchronized void deletePhotosAfterSave(Model.AppState state, Collection<String> removedFiles)
            throws IOException {
        save(state);
        if (removedFiles == null || removedFiles.isEmpty()) {
            return;
        }
        Set<String> referenced = Model.collectPhotoFiles(state);
        for (String fileName : removedFiles) {
            if (!isSafeBasename(fileName) || referenced.contains(fileName)) {
                continue;
            }
            File f = new File(photosDir, fileName);
            if (f.exists() && f.isFile()) {
                f.delete();
            }
        }
    }

    public synchronized void pruneOrphanPhotos(Model.AppState state) {
        if (this.readOnly || state == null || !photosDir.exists() || !photosDir.isDirectory()) {
            return;
        }
        Set<String> referenced = Model.collectPhotoFiles(state);
        File[] files = photosDir.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            if (f != null && f.isFile() && !referenced.contains(f.getName())) {
                f.delete();
            }
        }
    }

    public long computePhotosBytes() {
        if (!photosDir.exists() || !photosDir.isDirectory()) {
            return 0L;
        }
        File[] files = photosDir.listFiles();
        if (files == null) {
            return 0L;
        }
        long total = 0L;
        for (File f : files) {
            if (f != null && f.isFile()) {
                total += f.length();
            }
        }
        return total;
    }

    public int countPhotoFiles() {
        if (!photosDir.exists() || !photosDir.isDirectory()) {
            return 0;
        }
        File[] files = photosDir.listFiles();
        if (files == null) {
            return 0;
        }
        int count = 0;
        for (File f : files) {
            if (f != null && f.isFile()) {
                count++;
            }
        }
        return count;
    }

    /**
     * No readable copy is left. The damaged files are kept under new names and a new list starts, so the
     * user can restore a backup. If they cannot be moved aside, nothing may be written.
     */
    private LoadResult startFresh(LoadResult res, boolean stateMoved) {
        boolean moved = stateMoved && (!bakFile.exists() || bakFile.renameTo(uniqueCorruptFile()));
        this.readOnly = !moved;
        res.state = Model.freshState();
        res.readOnly = !moved;
        res.recoveredFromBackup = true;
        res.message = "Tệp dữ liệu bị hỏng và không có bản dự phòng đọc được. "
                + (moved ? "Tệp hỏng được giữ lại trong ứng dụng; danh sách mới đã mở. Hãy khôi phục từ bản sao lưu JSON nếu có."
                : "Ứng dụng chạy ở chế độ chỉ xem để không ghi đè.");
        return res;
    }

    private File uniqueCorruptFile() {
        String ts = Model.timestampForFilename();
        File f = new File(dataDir, "state.corrupt-" + ts + ".json");
        if (!f.exists()) {
            return f;
        }
        int n = 2;
        while (true) {
            File candidate = new File(dataDir, "state.corrupt-" + ts + "-" + n + ".json");
            if (!candidate.exists()) {
                return candidate;
            }
            n++;
        }
    }

    public static String stateToLocalJson(Model.AppState state) {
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
                                im.put("before", photoRefsToJson(item.before));
                                im.put("after", photoRefsToJson(item.after));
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

    private static List<Object> photoRefsToJson(List<Model.PhotoRef> refs) {
        List<Object> list = new ArrayList<Object>();
        if (refs != null) {
            for (Model.PhotoRef ref : refs) {
                Map<String, Object> ph = new LinkedHashMap<String, Object>();
                ph.put("id", ref.id);
                ph.put("date", safe(ref.date));
                ph.put("file", safe(ref.file));
                list.add(ph);
            }
        }
        return list;
    }

    @SuppressWarnings("unchecked")
    public static Model.AppState parseAndValidateLocal(String jsonText) {
        Object parsed = MiniJson.parse(jsonText);
        if (!(parsed instanceof Map)) {
            throw new IllegalArgumentException("Dữ liệu gốc phải là đối tượng JSON");
        }
        Map<String, Object> root = (Map<String, Object>) parsed;
        Object ver = root.get("version");
        if (!(ver instanceof Long) || ((Long) ver).longValue() != 1L) {
            throw new IllegalArgumentException("Phiên bản dữ liệu phải là số nguyên 1");
        }
        Object projectsObj = root.get("projects");
        if (!(projectsObj instanceof List) || ((List<?>) projectsObj).isEmpty()) {
            throw new IllegalArgumentException("Danh sách dự án phải là mảng không rỗng");
        }

        Set<String> ids = new HashSet<String>();
        Model.AppState state = new Model.AppState();
        state.version = 1;

        List<?> projects = (List<?>) projectsObj;
        for (int pi = 0; pi < projects.size(); pi++) {
            Map<String, Object> pm = requireMap(projects.get(pi), "Dự án #" + (pi + 1));
            Model.Project p = new Model.Project();
            p.id = requireUniqueId(pm, ids, "Mã dự án");
            p.name = requireString(pm, "name", "Tên dự án");

            Object roomsObj = pm.get("rooms");
            if (!(roomsObj instanceof List) || ((List<?>) roomsObj).isEmpty()) {
                throw new IllegalArgumentException("Mỗi dự án phải có ít nhất một khu vực");
            }
            List<?> rooms = (List<?>) roomsObj;
            for (int ri = 0; ri < rooms.size(); ri++) {
                Map<String, Object> rm = requireMap(rooms.get(ri), "Khu vực #" + (ri + 1));
                Model.Room r = new Model.Room();
                r.id = requireUniqueId(rm, ids, "Mã khu vực");
                r.name = requireString(rm, "name", "Tên khu vực");
                r.date = requireString(rm, "date", "Ngày kiểm tra");
                if (rm.containsKey("draft")) {
                    r.draft = requireString(rm, "draft", "Bản nháp");
                } else {
                    r.draft = "";
                }
                long nextVal = requireLong(rm, "next", "Chỉ số next");
                if (nextVal < 1L || nextVal > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException("Giá trị next phải là số nguyên >= 1");
                }
                r.next = (int) nextVal;

                List<?> items = requireList(rm, "items", "Danh sách lỗi");
                for (int ii = 0; ii < items.size(); ii++) {
                    Map<String, Object> im = requireMap(items.get(ii), "Lỗi #" + (ii + 1));
                    Model.DefectItem item = new Model.DefectItem();
                    item.id = requireUniqueId(im, ids, "Mã định danh lỗi");
                    long numVal = requireLong(im, "number", "Số thứ tự lỗi");
                    if (numVal < Integer.MIN_VALUE || numVal > Integer.MAX_VALUE) {
                        throw new IllegalArgumentException("Số thứ tự lỗi vượt phạm vi số nguyên");
                    }
                    item.number = (int) numVal;
                    item.status = requireString(im, "status", "Trạng thái lỗi");
                    if (!Model.isValidStatus(item.status)) {
                        throw new IllegalArgumentException("Trạng thái lỗi không hợp lệ: " + item.status);
                    }
                    item.text = requireString(im, "text", "Nội dung lỗi");
                    item.contractor = requireString(im, "contractor", "Nhà thầu");
                    item.note = requireString(im, "note", "Ghi chú");
                    item.reviewDate = requireString(im, "reviewDate", "Ngày tái kiểm");

                    item.before = parseLocalPhotoList(requireList(im, "before", "Ảnh hiện trạng"), ids);
                    item.after = parseLocalPhotoList(requireList(im, "after", "Ảnh tái kiểm"), ids);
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

    private static List<Model.PhotoRef> parseLocalPhotoList(List<?> arr, Set<String> ids) {
        List<Model.PhotoRef> out = new ArrayList<Model.PhotoRef>();
        for (int i = 0; i < arr.size(); i++) {
            Map<String, Object> ph = requireMap(arr.get(i), "Ảnh #" + (i + 1));
            String id = requireUniqueId(ph, ids, "Mã ảnh");
            String date = requireString(ph, "date", "Ngày ảnh");
            String file = requireString(ph, "file", "Tên tệp ảnh");
            if (!isSafeBasename(file)) {
                throw new IllegalArgumentException("Tên tệp ảnh không hợp lệ: " + file);
            }
            out.add(new Model.PhotoRef(id, date, file));
        }
        return out;
    }

    public static boolean isSafeBasename(String name) {
        if (name == null || name.isEmpty() || ".".equals(name) || "..".equals(name)) {
            return false;
        }
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0 || name.indexOf('\0') >= 0) {
            return false;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> requireMap(Object obj, String label) {
        if (!(obj instanceof Map)) {
            throw new IllegalArgumentException(label + " phải là đối tượng JSON");
        }
        return (Map<String, Object>) obj;
    }

    static List<?> requireList(Map<String, Object> map, String key, String label) {
        Object val = map.get(key);
        if (!(val instanceof List)) {
            throw new IllegalArgumentException(label + " (" + key + ") phải là mảng");
        }
        return (List<?>) val;
    }

    static String requireString(Map<String, Object> map, String key, String label) {
        if (!map.containsKey(key) || !(map.get(key) instanceof String)) {
            throw new IllegalArgumentException(label + " (" + key + ") phải là chuỗi");
        }
        return (String) map.get(key);
    }

    static long requireLong(Map<String, Object> map, String key, String label) {
        Object val = map.get(key);
        if (!(val instanceof Long)) {
            throw new IllegalArgumentException(label + " (" + key + ") phải là số nguyên");
        }
        return ((Long) val).longValue();
    }

    static String requireUniqueId(Map<String, Object> map, Set<String> ids, String label) {
        String id = requireString(map, "id", label);
        if (id.isEmpty()) {
            throw new IllegalArgumentException(label + " không được rỗng");
        }
        if (ids.contains(id)) {
            throw new IllegalArgumentException(label + " bị trùng: " + id);
        }
        ids.add(id);
        return id;
    }

    public static String readUtf8File(File file) throws IOException {
        return new String(readBytesFile(file), UTF_8);
    }

    /** First bytes of a file (fewer if the file is shorter). */
    static byte[] readHead(File file, int count) throws IOException {
        FileInputStream in = new FileInputStream(file);
        try {
            byte[] buf = new byte[count];
            int n = 0;
            int r;
            while (n < count && (r = in.read(buf, n, count - n)) > 0) {
                n += r;
            }
            return java.util.Arrays.copyOf(buf, n);
        } finally {
            in.close();
        }
    }

    static void copyFile(File file, java.io.OutputStream out) throws IOException {
        FileInputStream in = new FileInputStream(file);
        try {
            byte[] buf = new byte[1 << 16];
            int r;
            while ((r = in.read(buf)) > 0) {
                out.write(buf, 0, r);
            }
        } finally {
            in.close();
        }
    }

    public static byte[] readBytesFile(File file) throws IOException {
        FileInputStream fis = new FileInputStream(file);
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) >= 0) {
                if (n > 0) {
                    baos.write(buf, 0, n);
                }
            }
            return baos.toByteArray();
        } finally {
            try {
                fis.close();
            } catch (IOException ignored) {
            }
        }
    }

    public static void writeUtf8File(File file, String content) throws IOException {
        writeBytesFile(file, (content == null ? "" : content).getBytes(UTF_8));
    }

    public static void writeBytesFile(File file, byte[] bytes) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Không tạo được thư mục: " + parent.getAbsolutePath());
        }
        FileOutputStream fos = new FileOutputStream(file, false);
        try {
            fos.write(bytes);
            fos.flush();
            fos.getFD().sync();
        } finally {
            try {
                fos.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
