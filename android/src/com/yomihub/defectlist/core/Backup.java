package com.yomihub.defectlist.core;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Backup JSON v1 (same format as the web app: photos are data URLs).
 * Photos are streamed one at a time in both directions, so memory use does not grow with their number.
 */
public final class Backup {
    private static final Pattern HEADER = Pattern.compile("data:image/(jpeg|png|webp);base64");
    private static final Pattern EXTRACTED = Pattern.compile("data:image/(jpeg|png|webp);file,(\\d{1,9})");
    private static final int MAX_TEXT_CHARS = 48 * 1024 * 1024;
    private static final String TEMP_DIR = "restore_tmp";

    public static class RestoreResult {
        public Model.AppState state;
        public File preRestoreBackupFile;
        public int restoredPhotos;
    }

    /** A checked backup whose photos are already on disk, waiting for the user's confirmation. */
    public static final class Prepared {
        final File tempDir;
        final List<File> photos = new ArrayList<File>();
        Map<String, Object> root;
        public int projects;
        public int rooms;
        public int items;

        Prepared(File tempDir) {
            this.tempDir = tempDir;
        }

        public int photoCount() {
            return photos.size();
        }

        public void discard() {
            deleteRecursive(tempDir);
        }
    }

    private Backup() {
    }

    /** Writes the backup and returns how many photo files were missing (they are left out). */
    public static int export(Model.AppState state, File photosDir, OutputStream out) throws IOException {
        String token = "photo-" + UUID.randomUUID() + "-";
        List<File> files = new ArrayList<File>();
        int[] missing = {0};
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("version", Long.valueOf(1L));
        List<Object> projects = new ArrayList<Object>();
        for (Model.Project p : state.projects) {
            Map<String, Object> pm = new LinkedHashMap<String, Object>();
            pm.put("id", p.id);
            pm.put("name", safe(p.name));
            List<Object> rooms = new ArrayList<Object>();
            for (Model.Room r : p.rooms) {
                Map<String, Object> rm = new LinkedHashMap<String, Object>();
                rm.put("id", r.id);
                rm.put("name", safe(r.name));
                rm.put("date", safe(r.date));
                rm.put("draft", safe(r.draft));
                rm.put("next", Long.valueOf(r.next));
                List<Object> items = new ArrayList<Object>();
                for (Model.DefectItem item : r.items) {
                    Map<String, Object> im = new LinkedHashMap<String, Object>();
                    im.put("id", item.id);
                    im.put("number", Long.valueOf(item.number));
                    im.put("text", safe(item.text));
                    im.put("status", safe(item.status));
                    im.put("contractor", safe(item.contractor));
                    im.put("note", safe(item.note));
                    im.put("before", listPhotos(item.before, photosDir, token, files, missing));
                    im.put("after", listPhotos(item.after, photosDir, token, files, missing));
                    im.put("reviewDate", safe(item.reviewDate));
                    items.add(im);
                }
                rm.put("items", items);
                rooms.add(rm);
            }
            pm.put("rooms", rooms);
            projects.add(pm);
        }
        root.put("projects", projects);
        root.put("projectId", Model.currentProject(state).id);
        root.put("roomId", Model.currentRoom(state).id);

        // The token is random, so it cannot occur in what the user typed; swap each one for its photo.
        String text = MiniJson.stringify(root);
        Writer w = new BufferedWriter(new OutputStreamWriter(out, JsonStore.UTF_8), 1 << 16);
        int from = 0;
        for (int i = 0; i < files.size(); i++) {
            String mark = token + i + ".";
            int at = text.indexOf(mark, from);
            w.write(text, from, at - from);
            File f = files.get(i);
            w.write("data:image/" + ReportHtml.detectMimeSubtype(JsonStore.readHead(f, 12), f.getName()) + ";base64,");
            Base64Util.encode(f, w);
            from = at + mark.length();
        }
        w.write(text, from, text.length() - from);
        w.flush();
        return missing[0];
    }

    /** Writes the backup to a file; a failed or partial file is removed. */
    public static int export(Model.AppState state, File photosDir, File target) throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Không tạo được thư mục sao lưu.");
        }
        boolean ok = false;
        FileOutputStream fos = new FileOutputStream(target);
        try {
            int missing = export(state, photosDir, fos);
            fos.getFD().sync();
            ok = true;
            return missing;
        } finally {
            fos.close();
            if (!ok) {
                target.delete();
            }
        }
    }

    private static List<Object> listPhotos(List<Model.PhotoRef> refs, File dir, String token,
                                           List<File> files, int[] missing) {
        List<Object> out = new ArrayList<Object>();
        for (Model.PhotoRef ref : refs) {
            File f = JsonStore.isSafeBasename(ref.file) ? new File(dir, ref.file) : null;
            if (f == null || !f.isFile() || f.length() == 0L) {
                missing[0]++;
                continue;
            }
            Map<String, Object> ph = new LinkedHashMap<String, Object>();
            ph.put("id", ref.id);
            ph.put("date", safe(ref.date));
            ph.put("data", token + files.size() + ".");
            files.add(f);
            out.add(ph);
        }
        return out;
    }

    /**
     * Reads and checks a whole backup. Nothing the user has is changed: photos go to a temporary folder.
     * Call {@link Prepared#discard()} if it is not restored.
     */
    public static Prepared prepare(InputStream in, JsonStore store) throws IOException {
        File temp = new File(store.getDataDir(), TEMP_DIR);
        deleteRecursive(temp);
        if (!temp.mkdirs()) {
            throw new IOException("Không tạo được thư mục tạm để đọc bản sao lưu.");
        }
        Prepared p = new Prepared(temp);
        boolean ok = false;
        try {
            Reader reader = new BufferedReader(new InputStreamReader(in, JsonStore.UTF_8), 1 << 16);
            p.root = validate(MiniJson.parse(extractPhotos(reader, p)), p);
            ok = true;
            return p;
        } finally {
            if (!ok) {
                p.discard();
            }
        }
    }

    /** Copies the JSON text but moves every "data" string value to its own file, leaving a short reference. */
    private static String extractPhotos(Reader in, Prepared p) throws IOException {
        StringBuilder text = new StringBuilder(1 << 16);
        String lastString = null;   // last string seen; it is a key when a colon follows
        boolean afterColon = false;
        boolean started = false;
        int c;
        while ((c = in.read()) >= 0) {
            if (!started) {
                if (c == 0xFEFF || c == ' ' || c == '\n' || c == '\r' || c == '\t') {
                    continue;
                }
                if (c != '{') {
                    throw new IllegalArgumentException("Tệp này không phải bản sao lưu JSON.");
                }
                started = true;
            }
            if (text.length() > MAX_TEXT_CHARS) {
                throw new IllegalArgumentException("Tệp quá lớn hoặc không phải bản sao lưu của ứng dụng.");
            }
            if (c == '"') {
                if (afterColon && "data".equals(lastString)) {
                    text.append('"').append(readPhoto(in, p)).append('"');
                    lastString = null;
                } else {
                    int start = text.append('"').length();
                    boolean escaped = false;
                    while (true) {
                        c = in.read();
                        if (c < 0) {
                            throw new IllegalArgumentException("Bản sao lưu bị cắt ngang.");
                        }
                        if (c == '"' && !escaped) {
                            break;
                        }
                        text.append((char) c);
                        escaped = c == '\\' && !escaped;
                        if (text.length() > MAX_TEXT_CHARS) {
                            throw new IllegalArgumentException("Tệp quá lớn hoặc không phải bản sao lưu của ứng dụng.");
                        }
                    }
                    lastString = text.length() - start <= 16 ? text.substring(start) : null;
                    text.append('"');
                }
                afterColon = false;
            } else {
                text.append((char) c);
                if (c == ':') {
                    afterColon = true;
                } else if (c != ' ' && c != '\n' && c != '\r' && c != '\t') {
                    afterColon = false;
                    lastString = null;
                }
            }
        }
        return text.toString();
    }

    private static String readPhoto(Reader in, Prepared p) throws IOException {
        StringBuilder head = new StringBuilder();
        int c;
        while ((c = nextPhotoChar(in)) != ',') {
            if (c < 0 || head.length() > 40) {
                throw badPhoto();
            }
            head.append((char) c);
        }
        Matcher m = HEADER.matcher(head);
        if (!m.matches()) {
            throw badPhoto();
        }
        int index = p.photos.size();
        File file = new File(p.tempDir, index + "." + ReportHtml.extensionForSubtype(m.group(1)));
        OutputStream out = new BufferedOutputStream(new FileOutputStream(file), 1 << 16);
        try {
            char[] buf = new char[4 * 4096];
            int n = 0;
            boolean ended = false;
            while ((c = nextPhotoChar(in)) >= 0) {
                if (ended) {
                    throw badPhoto();
                }
                buf[n++] = (char) c;
                if (n == buf.length) {
                    byte[] part = Base64Util.decode(new String(buf, 0, n));
                    ended = part.length != n / 4 * 3;       // padding: this must be the last group
                    out.write(part);
                    n = 0;
                }
            }
            out.write(Base64Util.decode(new String(buf, 0, n)));
        } finally {
            out.close();
        }
        if (file.length() == 0L) {
            throw badPhoto();
        }
        p.photos.add(file);
        return "data:image/" + m.group(1) + ";file," + index;
    }

    /** Next character of the photo string, or -1 at its closing quote. Only the escape \/ is valid here. */
    private static int nextPhotoChar(Reader in) throws IOException {
        int c = in.read();
        if (c == '\\') {
            c = in.read();
            if (c != '/') {
                throw badPhoto();
            }
        } else if (c == '"') {
            return -1;
        }
        if (c < 0) {
            throw new IllegalArgumentException("Bản sao lưu bị cắt ngang.");
        }
        return c;
    }

    private static IllegalArgumentException badPhoto() {
        return new IllegalArgumentException("Bản sao lưu có ảnh không hợp lệ (chỉ nhận JPEG, PNG, WebP).");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> validate(Object parsed, Prepared p) {
        Map<String, Object> root = JsonStore.requireMap(parsed, "Bản sao lưu");
        if (JsonStore.requireLong(root, "version", "Phiên bản") != 1L) {
            throw new IllegalArgumentException("Phiên bản bản sao lưu phải là 1");
        }
        Set<String> ids = new HashSet<String>();
        List<?> projects = JsonStore.requireList(root, "projects", "Danh sách dự án");
        if (projects.isEmpty()) {
            throw new IllegalArgumentException("Bản sao lưu không có dự án nào");
        }
        for (Object po : projects) {
            Map<String, Object> pm = JsonStore.requireMap(po, "Dự án");
            JsonStore.requireUniqueId(pm, ids, "Mã dự án");
            JsonStore.requireString(pm, "name", "Tên dự án");
            List<?> rooms = JsonStore.requireList(pm, "rooms", "Danh sách khu vực");
            if (rooms.isEmpty()) {
                throw new IllegalArgumentException("Mỗi dự án phải có ít nhất một khu vực");
            }
            p.projects++;
            for (Object ro : rooms) {
                Map<String, Object> rm = JsonStore.requireMap(ro, "Khu vực");
                JsonStore.requireUniqueId(rm, ids, "Mã khu vực");
                JsonStore.requireString(rm, "name", "Tên khu vực");
                JsonStore.requireString(rm, "date", "Ngày kiểm tra");
                if (rm.containsKey("draft")) {
                    JsonStore.requireString(rm, "draft", "Bản nháp");
                }
                long next = JsonStore.requireLong(rm, "next", "Chỉ số next");
                if (next < 1L || next > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException("Chỉ số next phải là số nguyên >= 1");
                }
                p.rooms++;
                for (Object io : JsonStore.requireList(rm, "items", "Danh sách lỗi")) {
                    Map<String, Object> im = JsonStore.requireMap(io, "Lỗi");
                    JsonStore.requireUniqueId(im, ids, "Mã định danh lỗi");
                    long number = JsonStore.requireLong(im, "number", "Số thứ tự lỗi");
                    if (number < Integer.MIN_VALUE || number > Integer.MAX_VALUE) {
                        throw new IllegalArgumentException("Số thứ tự lỗi vượt phạm vi số nguyên");
                    }
                    String status = JsonStore.requireString(im, "status", "Trạng thái lỗi");
                    if (!Model.isValidStatus(status)) {
                        throw new IllegalArgumentException("Trạng thái lỗi không hợp lệ: " + status);
                    }
                    for (String key : new String[]{"text", "contractor", "note", "reviewDate"}) {
                        JsonStore.requireString(im, key, "Thông tin lỗi");
                    }
                    for (String key : new String[]{"before", "after"}) {
                        for (Object ho : JsonStore.requireList(im, key, "Danh sách ảnh")) {
                            Map<String, Object> ph = JsonStore.requireMap(ho, "Ảnh");
                            JsonStore.requireUniqueId(ph, ids, "Mã ảnh");
                            JsonStore.requireString(ph, "date", "Ngày ảnh");
                            photoFile(ph, p);
                        }
                    }
                    p.items++;
                }
            }
        }
        return root;
    }

    private static File photoFile(Map<String, Object> ph, Prepared p) {
        Matcher m = EXTRACTED.matcher(JsonStore.requireString(ph, "data", "Dữ liệu ảnh"));
        if (!m.matches() || Integer.parseInt(m.group(2)) >= p.photos.size()) {
            throw badPhoto();
        }
        return p.photos.get(Integer.parseInt(m.group(2)));
    }

    /** Replaces all data with a prepared backup. The current data is first exported into backupDir. */
    public static RestoreResult restore(Prepared p, JsonStore store, File backupDir) throws IOException {
        if (store.isReadOnly()) {
            throw new IllegalStateException("Chế độ chỉ xem");
        }
        File photosDir = store.getPhotosDir();
        List<File> installed = new ArrayList<File>();
        boolean ok = false;
        try {
            JsonStore.LoadResult current = store.load();
            if (current.readOnly) {
                throw new IllegalStateException("Không đọc được dữ liệu hiện tại nên không khôi phục.");
            }
            RestoreResult result = new RestoreResult();
            if (!backupDir.exists() && !backupDir.mkdirs()) {
                throw new IOException("Không tạo được thư mục sao lưu.");
            }
            result.preRestoreBackupFile = FileNaming.nextBackupFile(backupDir, Model.today());
            export(current.state, photosDir, result.preRestoreBackupFile);
            if (!photosDir.exists() && !photosDir.mkdirs()) {
                throw new IOException("Không tạo được thư mục ảnh.");
            }
            result.state = build(p, photosDir, installed);
            result.restoredPhotos = installed.size();
            store.save(result.state);
            ok = true;
            Set<String> kept = Model.collectPhotoFiles(result.state);
            for (String old : Model.collectPhotoFiles(current.state)) {
                if (JsonStore.isSafeBasename(old) && !kept.contains(old)) {
                    new File(photosDir, old).delete();
                }
            }
            return result;
        } finally {
            if (!ok) {
                for (File f : installed) {
                    f.delete();
                }
            }
            p.discard();
        }
    }

    @SuppressWarnings("unchecked")
    private static Model.AppState build(Prepared p, File photosDir, List<File> installed) throws IOException {
        Model.AppState state = new Model.AppState();
        state.version = 1;
        for (Object po : (List<Object>) p.root.get("projects")) {
            Map<String, Object> pm = (Map<String, Object>) po;
            Model.Project project = new Model.Project();
            project.id = (String) pm.get("id");
            project.name = (String) pm.get("name");
            for (Object ro : (List<Object>) pm.get("rooms")) {
                Map<String, Object> rm = (Map<String, Object>) ro;
                Model.Room room = new Model.Room();
                room.id = (String) rm.get("id");
                room.name = (String) rm.get("name");
                room.date = (String) rm.get("date");
                room.draft = rm.containsKey("draft") ? (String) rm.get("draft") : "";
                room.next = ((Long) rm.get("next")).intValue();
                for (Object io : (List<Object>) rm.get("items")) {
                    Map<String, Object> im = (Map<String, Object>) io;
                    Model.DefectItem item = new Model.DefectItem();
                    item.id = (String) im.get("id");
                    item.number = ((Long) im.get("number")).intValue();
                    item.text = (String) im.get("text");
                    item.status = (String) im.get("status");
                    item.contractor = (String) im.get("contractor");
                    item.note = (String) im.get("note");
                    item.reviewDate = (String) im.get("reviewDate");
                    item.before = install((List<Object>) im.get("before"), p, photosDir, installed);
                    item.after = install((List<Object>) im.get("after"), p, photosDir, installed);
                    room.items.add(item);
                }
                project.rooms.add(room);
            }
            state.projects.add(project);
        }
        Object pid = p.root.get("projectId");
        Object rid = p.root.get("roomId");
        state.projectId = pid instanceof String ? (String) pid : null;
        state.roomId = rid instanceof String ? (String) rid : null;
        state.projectId = Model.currentProject(state).id;
        state.roomId = Model.currentRoom(state).id;
        return state;
    }

    @SuppressWarnings("unchecked")
    private static List<Model.PhotoRef> install(List<Object> raw, Prepared p, File photosDir,
                                                List<File> installed) throws IOException {
        List<Model.PhotoRef> out = new ArrayList<Model.PhotoRef>();
        for (Object ho : raw) {
            Map<String, Object> ph = (Map<String, Object>) ho;
            File src = photoFile(ph, p);
            String name = src.getName();
            // A fresh name every time: it can never replace a photo that is still in use.
            File dst = new File(photosDir, Model.newId() + name.substring(name.lastIndexOf('.')));
            if (!src.renameTo(dst)) {
                throw new IOException("Không chép được ảnh từ bản sao lưu.");
            }
            installed.add(dst);
            out.add(new Model.PhotoRef((String) ph.get("id"), (String) ph.get("date"), dst.getName()));
        }
        return out;
    }

    private static void deleteRecursive(File target) {
        File[] children = target.listFiles();
        if (children != null) {
            for (File c : children) {
                deleteRecursive(c);
            }
        }
        target.delete();
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
