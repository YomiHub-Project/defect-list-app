import com.yomihub.defectlist.core.Backup;
import com.yomihub.defectlist.core.Base64Util;
import com.yomihub.defectlist.core.Escaper;
import com.yomihub.defectlist.core.FileNaming;
import com.yomihub.defectlist.core.JsonStore;
import com.yomihub.defectlist.core.MiniJson;
import com.yomihub.defectlist.core.Model;
import com.yomihub.defectlist.core.ReportHtml;
import com.yomihub.defectlist.core.ReportXlsx;
import com.yomihub.defectlist.core.ReportZip;
import com.yomihub.defectlist.update.Updater;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Pure JVM unit tests for com.yomihub.defectlist.core.
 * Runs with javac -source 8 -target 8 and java without Android SDK.
 */
public class CoreTests {

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static int passed = 0;
    private static int failed = 0;

    // Minimal valid 1x1 PNG (67 bytes)
    private static final byte[] SAMPLE_PNG = Base64Util.decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
    );

    // Minimal JPEG with SOF0 header indicating 16x12 (valid header for sniffing & dimension parsing)
    private static final byte[] SAMPLE_JPEG = new byte[]{
            (byte) 0xFF, (byte) 0xD8,
            (byte) 0xFF, (byte) 0xE0, 0x00, 0x10,
            'J', 'F', 'I', 'F', 0x00, 0x01, 0x01, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00,
            (byte) 0xFF, (byte) 0xC0, 0x00, 0x0B, 0x08, 0x00, 0x0C, 0x00, 0x10, 0x01, 0x01, 0x11, 0x00,
            (byte) 0xFF, (byte) 0xDA, 0x00, 0x08, 0x01, 0x01, 0x00, 0x00, 0x3F, 0x00,
            0x00, (byte) 0xFF, (byte) 0xD9
    };

    public static void main(String[] args) throws Exception {
        File tmpRoot = new File(System.getProperty("java.io.tmpdir"),
                "yomi-core-tests-" + System.currentTimeMillis());
        if (!tmpRoot.mkdirs()) {
            throw new RuntimeException("Cannot create temp dir: " + tmpRoot);
        }
        try {
            scratch = new File(tmpRoot, "scratch");
            run("Base64Util roundtrip & validation", new ThrowingRunnable() {
                public void run() { testBase64(); }
            });
            run("MiniJson types, escapes & errors", new ThrowingRunnable() {
                public void run() { testMiniJson(); }
            });
            run("Model codes, filter & stats", new ThrowingRunnable() {
                public void run() { testModel(); }
            });
            run("Escaper html, xml, sheet & filename", new ThrowingRunnable() {
                public void run() { testEscaper(); }
            });
            run("FileNaming collisions", new ThrowingRunnable() {
                public void run() throws Exception { testFileNaming(tmpRoot); }
            });
            run("JsonStore atomic save & recovery", new ThrowingRunnable() {
                public void run() throws Exception { testJsonStore(tmpRoot); }
            });
            run("Backup v1 export, validate & restore", new ThrowingRunnable() {
                public void run() throws Exception { testBackup(tmpRoot); }
            });
            run("Backup photo streaming", new ThrowingRunnable() {
                public void run() throws Exception { testBackupStreaming(tmpRoot); }
            });
            run("ReportHtml escaping, scope & images", new ThrowingRunnable() {
                public void run() throws Exception { testReportHtml(tmpRoot); }
            });
            run("ReportXlsx OOXML structure & formula safety", new ThrowingRunnable() {
                public void run() throws Exception { testReportXlsx(tmpRoot); }
            });
            run("ReportZip contents & photo naming", new ThrowingRunnable() {
                public void run() throws Exception { testReportZip(tmpRoot); }
            });
            run("Updater static helpers", new ThrowingRunnable() {
                public void run() throws Exception { testUpdaterStatic(tmpRoot); }
            });
        } finally {
            deleteRecursive(tmpRoot);
        }

        System.out.println("========================================");
        System.out.println("TOTAL: " + (passed + failed) + " tests, " + passed + " PASS, " + failed + " FAIL");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static void run(String name, ThrowingRunnable test) {
        try {
            test.run();
            passed++;
            System.out.println("[PASS] " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("[FAIL] " + name + " -> " + t.getMessage());
            t.printStackTrace(System.out);
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(msg + " (expected=<" + expected + ">, actual=<" + actual + ">)");
        }
    }

    private static void assertThrows(Class<? extends Throwable> type, ThrowingRunnable r, String msg) {
        try {
            r.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) {
                return;
            }
            throw new AssertionError(msg + " (expected " + type.getSimpleName() + ", got " + t.getClass().getSimpleName() + ": " + t.getMessage() + ")");
        }
        throw new AssertionError(msg + " (expected " + type.getSimpleName() + " to be thrown)");
    }

    private static void testBase64() {
        assertEquals("", Base64Util.encode(new byte[0]), "empty encode");
        assertTrue(Arrays.equals(new byte[0], Base64Util.decode("")), "empty decode");
        assertTrue(Arrays.equals(new byte[0], Base64Util.decode(" \r\n\t ")), "whitespace decode");

        byte[] all = new byte[256];
        for (int i = 0; i < 256; i++) {
            all[i] = (byte) i;
        }
        String enc = Base64Util.encode(all);
        byte[] dec = Base64Util.decode(enc);
        assertTrue(Arrays.equals(all, dec), "all 256 bytes roundtrip");

        assertEquals("Zg==", Base64Util.encode("f".getBytes(UTF_8)), "RFC 1 byte");
        assertEquals("Zm8=", Base64Util.encode("fo".getBytes(UTF_8)), "RFC 2 bytes");
        assertEquals("Zm9v", Base64Util.encode("foo".getBytes(UTF_8)), "RFC 3 bytes");

        String withWs = "Zm\r\n9v\tYg == ";
        assertEquals("foob", new String(Base64Util.decode(withWs), UTF_8), "ignore whitespace");

        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { Base64Util.decode("abc"); }
        }, "length not multiple of 4");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { Base64Util.decode("ab$d"); }
        }, "invalid char");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { Base64Util.decode("a=cd"); }
        }, "misplaced padding");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { Base64Util.decode("===="); }
        }, "all padding");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { Base64Util.encode(null); }
        }, "null encode");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { Base64Util.decode(null); }
        }, "null decode");
    }

    @SuppressWarnings("unchecked")
    private static void testMiniJson() {
        assertEquals(null, MiniJson.parse("null"), "null");
        assertEquals(Boolean.TRUE, MiniJson.parse(" true "), "true");
        assertEquals(Boolean.FALSE, MiniJson.parse("false"), "false");

        Object intVal = MiniJson.parse("42");
        assertTrue(intVal instanceof Long, "integer must be Long");
        assertEquals(Long.valueOf(42L), intVal, "42L");

        Object negVal = MiniJson.parse("-9007199254740993");
        assertTrue(negVal instanceof Long, "large negative integer must be Long");
        assertEquals(Long.valueOf(-9007199254740993L), negVal, "exact Long");

        Object dbl1 = MiniJson.parse("1.0");
        assertTrue(dbl1 instanceof Double, "1.0 must be Double");
        Object dbl2 = MiniJson.parse("1e2");
        assertTrue(dbl2 instanceof Double, "1e2 must be Double");
        Object dbl3 = MiniJson.parse("2.5E-1");
        assertTrue(dbl3 instanceof Double, "2.5E-1 must be Double");
        assertEquals(Double.valueOf(0.25), dbl3, "0.25");

        Map<String, Object> obj = (Map<String, Object>) MiniJson.parse(
                "{\"z\":\"Tiếng Việt \\\"ok\\\"\\n\\t\\u0007\\\\\\/\u0020\",\"a\":[1,2.0,null,true]}"
        );
        assertTrue(obj instanceof LinkedHashMap, "object uses LinkedHashMap");
        List<String> keys = new ArrayList<String>(obj.keySet());
        assertEquals("z", keys.get(0), "key order preserved");
        assertEquals("Tiếng Việt \"ok\"\n\t\u0007\\/ ", obj.get("z"), "escapes decoded");

        String roundtrip = MiniJson.stringify(obj);
        assertTrue(roundtrip.contains("\\u0007"), "control char escaped as \\u0007");
        assertTrue(roundtrip.contains("\\n\\t"), "newline/tab escaped");
        Object reparsed = MiniJson.parse(roundtrip);
        assertEquals(obj, reparsed, "stringify/parse roundtrip");

        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { MiniJson.parse("123 trailing"); }
        }, "reject trailing chars");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { MiniJson.parse("01"); }
        }, "reject leading zero");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { MiniJson.parse("[1,2,]"); }
        }, "reject trailing comma array");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { MiniJson.parse("{\"a\":1,}"); }
        }, "reject trailing comma object");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { MiniJson.parse("\"raw\nnewline\""); }
        }, "reject unescaped control char");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { MiniJson.parse("\"bad\\x\""); }
        }, "reject bad escape");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { MiniJson.parse("999999999999999999999999"); }
        }, "reject long overflow");
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() { MiniJson.stringify(Double.valueOf(Double.NaN)); }
        }, "reject NaN stringify");
    }

    private static void testModel() {
        Model.AppState state = Model.freshState();
        assertEquals(1, state.version, "version 1");
        assertEquals(1, state.projects.size(), "one default project");
        assertEquals("Dự án mẫu", state.projects.get(0).name, "default project name");
        assertEquals("Khu vực chung", state.projects.get(0).rooms.get(0).name, "default room name");

        Model.Room room = Model.currentRoom(state);
        room.draft = "giữ bản nháp";
        assertEquals(0, Model.addLines(room, "  \r\n  \n"), "blank lines add 0");
        assertEquals("giữ bản nháp", room.draft, "draft preserved when 0 lines added");

        int added = Model.addLines(room, "  Nứt tường phòng khách \r\n\n  Sơn bong tróc  \n  Cửa lệch ");
        assertEquals(3, added, "3 lines added");
        assertEquals("", room.draft, "draft cleared after add");
        assertEquals(4, room.next, "next incremented to 4");
        assertEquals("DF001", room.items.get(0).code(), "DF001");
        assertEquals("DF002", room.items.get(1).code(), "DF002");
        assertEquals("DF003", room.items.get(2).code(), "DF003");

        // Deleting DF002 must not reuse DF002
        room.items.remove(1);
        Model.addLines(room, "Gạch vỡ");
        assertEquals("DF004", room.items.get(2).code(), "DF004 not reusing DF002");

        room.items.get(0).contractor = "Văn Lang";
        room.items.get(0).status = Model.STATUS_DONE;
        room.items.get(0).before.add(new Model.PhotoRef(Model.newId(), "2026-12-23", "p1.jpg"));
        room.items.get(1).contractor = "Avalno";
        room.items.get(1).status = Model.STATUS_PASS;
        room.items.get(2).note = "Kiểm tra lại cửa sổ";
        room.items.get(2).status = Model.STATUS_FAIL;

        assertTrue(Model.isReviewStatus(Model.STATUS_PASS), "PASS is review status");
        assertTrue(Model.isReviewStatus(Model.STATUS_FAIL), "FAIL is review status");
        assertTrue(!Model.isReviewStatus(Model.STATUS_DONE), "DONE is not review status");

        // Vietnamese case-insensitive search
        assertEquals(1, Model.filterItems(room, "văn lang", "all").size(), "search contractor vi");
        assertEquals(1, Model.filterItems(room, "df004", "all").size(), "search code");
        assertEquals(1, Model.filterItems(room, "nứt tường", "all").size(), "search text vi");
        assertEquals(1, Model.filterItems(room, "CỬA SỔ", "all").size(), "search note vi uppercase");
        assertEquals(2, Model.filterItems(room, "", "noPhoto").size(), "filter noPhoto");
        assertEquals(1, Model.filterItems(room, "", Model.STATUS_PASS).size(), "filter passed");

        Model.Stats stats = Model.computeStats(room);
        assertEquals(3, stats.total, "total");
        assertEquals(1, stats.pictured, "pictured");
        assertEquals(1, stats.done, "done");
        assertEquals(1, stats.passed, "passed");
        assertEquals(67, stats.progressPercent(), "progressPercent (1+1)/3 = 67%");

        Model.Stats emptyStats = Model.computeStats(Model.makeRoom("Empty"));
        assertEquals(0, emptyStats.progressPercent(), "empty stats 0%");

        Model.AppState copy = Model.deepCopy(state);
        copy.projects.get(0).rooms.get(0).items.get(0).text = "MUTATED";
        assertEquals("Nứt tường phòng khách", room.items.get(0).text, "deepCopy isolated");
    }

    private static void testEscaper() {
        assertEquals("&lt;script&gt;&quot;&amp;&#39;",
                Escaper.html("<script>\"&'"), "html escape");
        assertEquals("A\t\n\rB &lt;&gt;&quot;&apos;&amp;",
                Escaper.xml("A\u0000\u0007\t\n\r\u000B\u001FB <>\"'&"), "xml strips control chars & escapes");

        Set<String> used = new HashSet<String>();
        String s1 = Escaper.sanitizeSheetName("'Tầng 1: Phòng [A/B]*?'", used);
        assertTrue(!s1.contains(":") && !s1.contains("[") && !s1.contains("/") && !s1.contains("*"), "sheet forbidden chars");
        assertTrue(!s1.startsWith("'") && !s1.endsWith("'"), "sheet quotes trimmed");
        assertTrue(s1.length() <= 31, "sheet max 31");

        String longName = "Khu vực kiểm tra rất dài số một hai ba bốn năm sáu bảy";
        String l1 = Escaper.sanitizeSheetName(longName, used);
        String l2 = Escaper.sanitizeSheetName(longName, used);
        String l3 = Escaper.sanitizeSheetName(longName.toUpperCase(), used);
        assertTrue(l1.length() <= 31 && l2.length() <= 31 && l3.length() <= 31, "deduped <= 31");
        assertTrue(!l1.equalsIgnoreCase(l2) && !l2.equalsIgnoreCase(l3), "case-insensitive unique");

        String safeFile = Escaper.safeFilenamePart("Tầng 1: A/B*C?\"<>|.");
        assertTrue(safeFile.startsWith("Tầng 1_"), "keeps Vietnamese chars");
        assertTrue(!safeFile.contains("/") && !safeFile.contains(":") && !safeFile.contains("*"), "removes forbidden");
    }

    private static void testFileNaming(File tmpRoot) throws IOException {
        File dir = new File(tmpRoot, "naming");
        dir.mkdirs();

        File r1 = FileNaming.nextReportFile(dir, "2026-12-23", "html");
        assertEquals("Defect-list-2026-12-23.html", r1.getName(), "first report");
        JsonStore.writeUtf8File(r1, "x");

        File r2 = FileNaming.nextReportFile(dir, "2026-12-23", ".html");
        assertEquals("Defect-list-2026-12-23-2.html", r2.getName(), "second report");
        JsonStore.writeUtf8File(r2, "x");

        File r3 = FileNaming.nextReportFile(dir, "2026-12-23", "html");
        assertEquals("Defect-list-2026-12-23-3.html", r3.getName(), "third report");

        File b1 = FileNaming.nextBackupFile(dir, "2026-12-23");
        assertEquals("Defect-list-backup-2026-12-23.json", b1.getName(), "first backup");
        JsonStore.writeUtf8File(b1, "x");
        File b2 = FileNaming.nextBackupFile(dir, "2026-12-23");
        assertEquals("Defect-list-backup-2026-12-23-2.json", b2.getName(), "second backup");
    }

    private static void testJsonStore(File tmpRoot) throws Exception {
        // 1. Fresh load
        File dir1 = new File(tmpRoot, "store1");
        JsonStore store = new JsonStore(dir1);
        JsonStore.LoadResult lr0 = store.load();
        assertTrue(!lr0.readOnly, "fresh not readonly");
        assertTrue(!lr0.recoveredFromBackup, "fresh not recovered");

        // 2. Save + photo + reload
        Model.AppState st = lr0.state;
        Model.Room r = Model.currentRoom(st);
        Model.addLines(r, "Lỗi ban đầu");
        String p1 = "p1.png";
        String p2 = "p2.jpg";
        store.getPhotosDir().mkdirs();
        JsonStore.writeBytesFile(new File(store.getPhotosDir(), p1), SAMPLE_PNG);
        JsonStore.writeBytesFile(new File(store.getPhotosDir(), p2), SAMPLE_JPEG);
        r.items.get(0).before.add(new Model.PhotoRef(Model.newId(), "2026-12-23", p1));
        r.items.get(0).after.add(new Model.PhotoRef(Model.newId(), "2026-12-23", p2));
        store.save(st);

        assertEquals(2, store.countPhotoFiles(), "2 photo files");
        assertEquals((long) (SAMPLE_PNG.length + SAMPLE_JPEG.length), store.computePhotosBytes(), "photo bytes");

        // 3. Second save creates .bak
        Model.addLines(r, "Lỗi thứ hai");
        store.save(st);
        assertTrue(store.getBakFile().exists(), ".bak created on second save");

        // 4. Simulated mid-write failure keeps old state.json intact
        JsonStore.failNextWriteForTest = true;
        Model.AppState brokenAttempt = Model.deepCopy(st);
        Model.addLines(Model.currentRoom(brokenAttempt), "Không được lưu");
        assertThrows(IOException.class, new ThrowingRunnable() {
            public void run() throws Exception {
                store.save(brokenAttempt);
            }
        }, "simulated write failure throws");
        assertEquals(2, store.load().state.projects.get(0).rooms.get(0).items.size(), "old state intact after failed write");

        // 5. deletePhotosAfterSave removes p2 only after save succeeds
        r.items.get(0).after.clear();
        JsonStore.failNextWriteForTest = true;
        assertThrows(IOException.class, new ThrowingRunnable() {
            public void run() throws Exception {
                store.deletePhotosAfterSave(st, Collections.singletonList(p2));
            }
        }, "deletePhotosAfterSave fails when save fails");
        assertTrue(new File(store.getPhotosDir(), p2).exists(), "p2 still exists after failed save");

        store.deletePhotosAfterSave(st, Arrays.asList(p1, p2));
        assertTrue(new File(store.getPhotosDir(), p1).exists(), "referenced p1 preserved");
        assertTrue(!new File(store.getPhotosDir(), p2).exists(), "unreferenced p2 deleted");

        // 6. Corrupt state.json with valid .bak -> renames corrupt file & recovers
        JsonStore.writeUtf8File(store.getStateFile(), "{broken json");
        JsonStore.LoadResult rec = store.load();
        assertTrue(rec.recoveredFromBackup, "recoveredFromBackup=true");
        assertTrue(!rec.readOnly, "recovered not readonly");
        assertTrue(rec.corruptBackupName != null && rec.corruptBackupName.startsWith("state.corrupt-"), "corrupt file renamed");
        assertTrue(new File(dir1, rec.corruptBackupName).exists(), "corrupt backup exists on disk");
        assertEquals(2, rec.state.projects.get(0).rooms.get(0).items.size(), "recovered previous .bak snapshot");
        assertEquals(1, rec.state.projects.get(0).rooms.get(0).items.get(0).after.size(), "recovered .bak holds snapshot before deletePhotosAfterSave");

        // 7. Corrupt state.json, with no .bak or a corrupt one -> damaged files kept, new writable list
        for (int k = 0; k < 2; k++) {
            File dir2 = new File(tmpRoot, "store2-" + k);
            dir2.mkdirs();
            JsonStore.writeUtf8File(new File(dir2, "state.json"), "{totally invalid");
            if (k == 1) {
                JsonStore.writeUtf8File(new File(dir2, "state.json.bak"), "{also invalid");
            }
            JsonStore store2 = new JsonStore(dir2);
            JsonStore.LoadResult fr = store2.load();
            assertTrue(!fr.readOnly && !store2.isReadOnly(), "writable after corruption");
            assertTrue(fr.message != null && fr.message.length() > 0, "user is told");
            assertEquals(1 + k, dir2.list().length, "damaged files kept");
            store2.save(fr.state);
            assertEquals(2 + k, dir2.list().length, "damaged files still kept after save");
        }

        // 8. I/O error reading state.json (directory instead of file) -> readOnly=true, not renamed
        File dir3 = new File(tmpRoot, "store3");
        dir3.mkdirs();
        File dirAsState = new File(dir3, "state.json");
        dirAsState.mkdirs();
        JsonStore store3 = new JsonStore(dir3);
        JsonStore.LoadResult ioRes = store3.load();
        assertTrue(ioRes.readOnly, "IO error -> readOnly");
        assertTrue(dirAsState.exists() && dirAsState.isDirectory(), "state.json untouched on IO error");

        // 9. pruneOrphanPhotos
        File orphan = new File(store.getPhotosDir(), "orphan.jpg");
        JsonStore.writeBytesFile(orphan, SAMPLE_JPEG);
        store.pruneOrphanPhotos(st);
        assertTrue(!orphan.exists(), "orphan deleted");
        assertTrue(new File(store.getPhotosDir(), p1).exists(), "referenced kept");
    }

    private static Backup.Prepared prepare(String json, JsonStore store) throws IOException {
        return Backup.prepare(new ByteArrayInputStream(json.getBytes(Charset.forName("UTF-8"))), store);
    }

    private static File scratch;

    private static void checkBackup(String json) throws IOException {
        Backup.Prepared p = prepare(json, new JsonStore(scratch));
        p.discard();
    }

    private static String exportBackup(Model.AppState s, File photos) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Backup.export(s, photos, out);
        return new String(out.toByteArray(), Charset.forName("UTF-8"));
    }

    private static Backup.RestoreResult restoreBackup(String json, JsonStore store, File dir) throws IOException {
        return Backup.restore(prepare(json, store), store, dir);
    }

    private static void testBackupStreaming(File tmpRoot) throws Exception {
        JsonStore store = new JsonStore(new File(tmpRoot, "stream-data"));
        Model.AppState s = store.load().state;
        Model.Room r = Model.currentRoom(s);
        Model.addLines(r, "\"data\":\"data:image/png;base64,AAAA\" \\ photo-0. 😀");
        store.getPhotosDir().mkdirs();
        // Sizes around the 3-byte groups and the 12288/16384 block limits
        int[] sizes = {1, 2, 3, 12287, 12288, 12289, 24575, 24576, 24577, 49152, 500001};
        List<byte[]> bytes = new ArrayList<byte[]>();
        for (int n : sizes) {
            byte[] b = new byte[n];
            new java.util.Random(n).nextBytes(b);
            JsonStore.writeBytesFile(new File(store.getPhotosDir(), "s" + n + ".jpg"), b);
            r.items.get(0).before.add(new Model.PhotoRef("s" + n, "2026-12-23", "s" + n + ".jpg"));
            bytes.add(b);
        }
        r.items.get(0).after.add(new Model.PhotoRef("gone", "2026-12-23", "gone.jpg"));
        store.save(s);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertEquals(1, Backup.export(s, store.getPhotosDir(), out), "missing photo is counted, not fatal");
        String json = new String(out.toByteArray(), Charset.forName("UTF-8"));
        MiniJson.parse(json);
        Backup.RestoreResult rr = restoreBackup(json, store, new File(tmpRoot, "stream-out"));
        Model.DefectItem it = Model.currentRoom(rr.state).items.get(0);
        assertEquals(r.items.get(0).text, it.text, "text that looks like a photo is untouched");
        for (int i = 0; i < sizes.length; i++) {
            assertTrue(Arrays.equals(bytes.get(i), JsonStore.readBytesFile(new File(store.getPhotosDir(), it.before.get(i).file))), "photo " + sizes[i]);
        }
        assertEquals(0, it.after.size(), "missing photo left out");
        assertTrue(!new File(tmpRoot, "stream-data/restore_tmp").exists(), "temporary folder removed");
        restoreBackup(json.replace("/", "\\/"), store, new File(tmpRoot, "stream-out"));   // escaped slashes are valid JSON
        assertRejectsBackup(json.substring(0, json.length() / 2), "truncated");
        assertRejectsBackup(json.replace("\"data\":\"data:image/jpeg;base64,", "\"\\u0064ata\":\"data:image/jpeg;file,99999"), "forged reference");
        assertRejectsBackup("PK not json", "other file type");
    }

    private static void testBackup(File tmpRoot) throws Exception {
        File dataDir = new File(tmpRoot, "backup-data");
        File backupDir = new File(tmpRoot, "backup-out");
        JsonStore store = new JsonStore(dataDir);
        Model.AppState initial = store.load().state;
        Model.Room r = Model.currentRoom(initial);
        Model.addLines(r, "Lỗi cũ");
        store.getPhotosDir().mkdirs();
        JsonStore.writeBytesFile(new File(store.getPhotosDir(), "old.jpg"), SAMPLE_JPEG);
        r.items.get(0).before.add(new Model.PhotoRef("old-photo-id", "2026-12-20", "old.jpg"));
        store.save(initial);

        // Build valid backup v1 with missing "draft" field (allowed by spec) and 1 PNG photo
        String pngB64 = Base64Util.encode(SAMPLE_PNG);
        String validJson = "{"
                + "\"version\":1,"
                + "\"projects\":[{\"id\":\"p1\",\"name\":\"Dự án khôi phục\",\"rooms\":[{"
                + "\"id\":\"r1\",\"name\":\"Tầng 2\",\"date\":\"2026-12-23\",\"next\":2,"
                + "\"items\":[{\"id\":\"i1\",\"number\":1,\"text\":\"Lỗi mới\",\"status\":\"Đã xử lý\","
                + "\"contractor\":\"Gia An\",\"note\":\"ok\",\"reviewDate\":\"\","
                + "\"before\":[{\"id\":\"ph1\",\"date\":\"2026-12-23\",\"data\":\"data:image/png;base64," + pngB64 + "\"}],"
                + "\"after\":[]}]"
                + "}]}],"
                + "\"projectId\":\"p1\",\"roomId\":\"r1\""
                + "}";

        // validateRawV1 accepts valid backup
        checkBackup(validJson);

        // Roundtrip exportJsonV1
        String exported = exportBackup(initial, store.getPhotosDir());
        assertTrue(exported.contains("data:image/jpeg;base64,"), "export embeds jpeg data URL");
        checkBackup(exported);

        // Reject invalid variations
        assertRejectsBackup(validJson.replace("\"version\":1", "\"version\":2"), "wrong version");
        assertRejectsBackup(validJson.replace("\"version\":1", "\"version\":1.0"), "double version");
        assertRejectsBackup("{\"version\":1,\"projects\":[]}", "empty projects");
        assertRejectsBackup("{\"version\":1,\"projects\":[{\"id\":\"p1\",\"name\":\"A\",\"rooms\":[]}]}", "empty rooms");
        assertRejectsBackup(validJson.replace("\"id\":\"ph1\"", "\"id\":\"i1\""), "duplicate id");
        assertRejectsBackup(validJson.replace("\"id\":\"p1\"", "\"id\":\"\""), "empty id");
        assertRejectsBackup(validJson.replace("\"next\":2", "\"next\":0"), "next < 1");
        assertRejectsBackup(validJson.replace("\"next\":2", "\"next\":2.0"), "next float");
        assertRejectsBackup(validJson.replace("\"number\":1", "\"number\":1.5"), "number float");
        assertRejectsBackup(validJson.replace("\"Đã xử lý\"", "\"Trạng thái lạ\""), "invalid status");
        assertRejectsBackup(validJson.replace("data:image/png;base64,", "data:image/gif;base64,"), "invalid mime");
        assertRejectsBackup(validJson.replace("base64," + pngB64, "base64,!!!"), "invalid base64");
        assertRejectsBackup(validJson.replace("base64," + pngB64, "base64,"), "empty base64");
        assertRejectsBackup(validJson.replace("\"name\":\"Tầng 2\"", "\"name\":123"), "non-string name");

        // Simulated save failure during restore must preserve old state & old photo
        JsonStore.failNextWriteForTest = true;
        assertThrows(IOException.class, new ThrowingRunnable() {
            public void run() throws Exception {
                restoreBackup(validJson, store, backupDir);
            }
        }, "restore fails when save fails");
        assertTrue(new File(store.getPhotosDir(), "old.jpg").exists(), "old photo preserved on failed restore");
        assertEquals("Dự án mẫu", store.load().state.projects.get(0).name, "old state preserved on failed restore");

        // Successful restore
        Backup.RestoreResult rr = restoreBackup(validJson, store, backupDir);
        assertEquals(1, rr.restoredPhotos, "restored 1 photo");
        assertTrue(rr.preRestoreBackupFile != null && rr.preRestoreBackupFile.exists(), "pre-restore backup created");
        assertTrue(!new File(store.getPhotosDir(), "old.jpg").exists(), "old unreferenced photo deleted after restore");
        assertEquals("Dự án khôi phục", store.load().state.projects.get(0).name, "restored project persisted");
        assertEquals("", store.load().state.projects.get(0).rooms.get(0).draft, "missing draft defaulted to empty");

        // Re-restore backup with SAME photo id as existing file in photos/ must not clobber existing file if save fails
        String existingPhotoFile = rr.state.projects.get(0).rooms.get(0).items.get(0).before.get(0).file;
        byte[] existingPhotoBytesBefore = JsonStore.readBytesFile(new File(store.getPhotosDir(), existingPhotoFile));
        JsonStore.failNextWriteForTest = true;
        assertThrows(IOException.class, new ThrowingRunnable() {
            public void run() throws Exception {
                restoreBackup(validJson, store, backupDir);
            }
        }, "re-restore fails when save fails");
        assertTrue(Arrays.equals(existingPhotoBytesBefore,
                JsonStore.readBytesFile(new File(store.getPhotosDir(), existingPhotoFile))),
                "existing photo untouched on failed re-restore");

        // Successful re-restore replaces old file after save
        Backup.RestoreResult rr2 = restoreBackup(validJson, store, backupDir);
        String newPhotoFile = rr2.state.projects.get(0).rooms.get(0).items.get(0).before.get(0).file;
        assertTrue(!existingPhotoFile.equals(newPhotoFile), "collision avoided before commit");
        assertTrue(new File(store.getPhotosDir(), newPhotoFile).exists(), "new photo installed");
        assertTrue(!new File(store.getPhotosDir(), existingPhotoFile).exists(), "old photo removed after commit");

        // Ensure no temp restore dir leaked
        File[] children = dataDir.listFiles();
        for (File c : children) {
            assertTrue(!c.getName().startsWith("photos_restore_tmp_"), "temp restore dir cleaned up: " + c.getName());
        }
    }

    private static void assertRejectsBackup(final String json, String label) {
        assertThrows(IllegalArgumentException.class, new ThrowingRunnable() {
            public void run() throws Exception {
                checkBackup(json);
            }
        }, "should reject: " + label);
    }

    private static Model.AppState makeReportTestState(File photosDir) throws IOException {
        photosDir.mkdirs();
        JsonStore.writeBytesFile(new File(photosDir, "img1.png"), SAMPLE_PNG);
        JsonStore.writeBytesFile(new File(photosDir, "img2.jpg"), SAMPLE_JPEG);

        Model.AppState st = Model.freshState();
        st.projects.get(0).name = "Dự án <Alpha> & \"Beta\"";
        Model.Room r1 = st.projects.get(0).rooms.get(0);
        r1.name = "Tầng 1: Phòng [A/B]*?";
        r1.date = "2026-12-23";
        Model.addLines(r1, "=SUM(A1:A5) <script>alert('xss')</script>\n+1-2 Lỗi có control\u0007char");
        r1.items.get(0).contractor = "Văn Lang & Co";
        r1.items.get(0).status = Model.STATUS_PASS;
        r1.items.get(0).reviewDate = "2026-12-24";
        r1.items.get(0).note = "Đã xử lý\ndòng 2";
        r1.items.get(0).before.add(new Model.PhotoRef("id-p1", "2026-12-23", "img1.png"));
        r1.items.get(0).after.add(new Model.PhotoRef("id-p2", "2026-12-24", "img2.jpg"));

        Model.Room r2 = Model.makeRoom("Tầng 2");
        r2.date = "2026-12-23";
        Model.addLines(r2, "Lỗi ở tầng 2");
        st.projects.get(0).rooms.add(r2);
        return st;
    }

    private static void testReportHtml(File tmpRoot) throws Exception {
        File photosDir = new File(tmpRoot, "html-photos");
        Model.AppState st = makeReportTestState(photosDir);

        ReportHtml.ScopeData roomScope = ReportHtml.buildScope(st, "room", "", "all");
        assertEquals(1, roomScope.rooms.size(), "room scope has 1 room");
        assertEquals(2, roomScope.totalItems, "room scope has 2 items");

        ReportHtml.ScopeData projScope = ReportHtml.buildScope(st, "project", "", "all");
        assertEquals(2, projScope.rooms.size(), "project scope has 2 rooms");
        assertEquals(3, projScope.totalItems, "project scope has 3 items");

        ReportHtml.ScopeData filteredScope = ReportHtml.buildScope(st, "filtered", "sum", Model.STATUS_PASS);
        assertEquals(1, filteredScope.totalItems, "filtered scope has 1 item");

        java.io.StringWriter hw = new java.io.StringWriter();
        ReportHtml.write(projScope, photosDir, hw);
        String html = hw.toString();
        assertTrue(html.contains("DANH SÁCH LỖI – DEFECT LIST"), "title present");
        assertTrue(html.contains("A4 landscape"), "A4 landscape CSS");
        assertTrue(html.contains("table-header-group"), "repeating header CSS");
        assertTrue(html.contains("width:8%") && html.contains("width:24%") && html.contains("width:23%") && html.contains("width:22%"), "column widths");
        assertTrue(!html.contains("<script>alert"), "script tag escaped");
        assertTrue(html.contains("&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;"), "escaped XSS payload");
        assertTrue(html.contains("data:image/png;base64,"), "PNG embedded");
        assertTrue(html.contains("data:image/jpeg;base64,"), "JPEG embedded");
        assertTrue(html.contains("<figcaption>2026-12-23</figcaption>"), "photo caption date");
    }

    private static void testReportXlsx(File tmpRoot) throws Exception {
        File photosDir = new File(tmpRoot, "xlsx-photos");
        Model.AppState st = makeReportTestState(photosDir);
        ReportHtml.ScopeData scope = ReportHtml.buildScope(st, "project", "", "all");

        File outXlsx = new File(tmpRoot, "report.xlsx");
        ReportXlsx.generate(scope, photosDir, outXlsx);
        assertTrue(outXlsx.exists() && outXlsx.length() > 0, "xlsx generated");

        ZipFile zip = new ZipFile(outXlsx);
        try {
            assertTrue(zip.getEntry("[Content_Types].xml") != null, "has Content_Types");
            assertTrue(zip.getEntry("_rels/.rels") != null, "has root rels");
            assertTrue(zip.getEntry("xl/workbook.xml") != null, "has workbook.xml");
            assertTrue(zip.getEntry("xl/_rels/workbook.xml.rels") != null, "has workbook rels");
            assertTrue(zip.getEntry("xl/styles.xml") != null, "has styles.xml");
            assertTrue(zip.getEntry("xl/worksheets/sheet1.xml") != null, "has sheet1");
            assertTrue(zip.getEntry("xl/worksheets/sheet2.xml") != null, "has sheet2");
            assertTrue(zip.getEntry("xl/drawings/drawing1.xml") != null, "has drawing1");
            assertTrue(zip.getEntry("xl/drawings/_rels/drawing1.xml.rels") != null, "has drawing1 rels");
            assertTrue(zip.getEntry("xl/worksheets/_rels/sheet1.xml.rels") != null, "has sheet1 rels");
            assertTrue(zip.getEntry("xl/media/image1.png") != null, "has image1.png");
            assertTrue(zip.getEntry("xl/media/image2.jpg") != null, "has image2.jpg");

            // Parse every XML entry to prove strict XML 1.0 well-formedness
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setNamespaceAware(true);
            DocumentBuilder db = dbf.newDocumentBuilder();
            List<? extends ZipEntry> entries = Collections.list(zip.entries());
            for (ZipEntry e : entries) {
                if (e.getName().endsWith(".xml") || e.getName().endsWith(".rels")) {
                    byte[] bytes = readAll(zip.getInputStream(e));
                    db.parse(new ByteArrayInputStream(bytes));
                }
            }

            String workbookXml = new String(readAll(zip.getInputStream(zip.getEntry("xl/workbook.xml"))), UTF_8);
            assertTrue(workbookXml.contains("_xlnm.Print_Titles"), "has Print_Titles");

            String sheet1Xml = new String(readAll(zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml"))), UTF_8);
            assertTrue(sheet1Xml.contains("t=\"inlineStr\""), "uses inlineStr");
            assertTrue(!sheet1Xml.contains("<f>") && !sheet1Xml.contains("<f "), "no formula tags");
            assertTrue(sheet1Xml.contains("=SUM(A1:A5)"), "=SUM kept as literal string");
            assertTrue(sheet1Xml.contains("+1-2"), "+1-2 kept as literal string");
            assertTrue(sheet1Xml.indexOf('\u0007') < 0, "control char stripped");

            String drawingXml = new String(readAll(zip.getInputStream(zip.getEntry("xl/drawings/drawing1.xml"))), UTF_8);
            assertTrue(drawingXml.contains("oneCellAnchor"), "uses oneCellAnchor");
            assertTrue(sheet1Xml.contains("<drawing r:id=\"rId1\"/>"), "sheet1 references drawing1");
            String sheet2Xml = new String(readAll(zip.getInputStream(zip.getEntry("xl/worksheets/sheet2.xml"))), UTF_8);
            assertTrue(!sheet2Xml.contains("<drawing"), "sheet2 without images has no drawing tag");
            assertTrue(zip.getEntry("xl/worksheets/_rels/sheet2.xml.rels") == null, "sheet2 has no drawing rels");
        } finally {
            zip.close();
        }
    }

    private static void testReportZip(File tmpRoot) throws Exception {
        File photosDir = new File(tmpRoot, "zip-photos");
        Model.AppState st = makeReportTestState(photosDir);
        ReportHtml.ScopeData scope = ReportHtml.buildScope(st, "project", "", "all");
        scope.exportDate = "2026-12-23";

        File outZip = new File(tmpRoot, "report.zip");
        ReportZip.generate(scope, photosDir, outZip);
        assertTrue(outZip.exists() && outZip.length() > 0, "zip generated");

        ZipFile zip = new ZipFile(outZip);
        try {
            assertTrue(zip.getEntry("Defect-list-2026-12-23.html") != null, "has html report");
            assertTrue(zip.getEntry("Defect-list-2026-12-23.xlsx") != null, "has xlsx report");

            Set<String> names = new HashSet<String>();
            for (ZipEntry e : Collections.list(zip.entries())) {
                names.add(e.getName());
            }
            boolean hasBefore = false;
            boolean hasAfter = false;
            for (String n : names) {
                if (n.startsWith("photos/") && n.endsWith("/DF001_hien_trang_1.png")) {
                    hasBefore = true;
                }
                if (n.startsWith("photos/") && n.endsWith("/DF001_tai_kiem_1.jpg")) {
                    hasAfter = true;
                }
            }
            assertTrue(hasBefore, "has DF001_hien_trang_1.png");
            assertTrue(hasAfter, "has DF001_tai_kiem_1.jpg");
        } finally {
            zip.close();
        }
    }

    private static void testUpdaterStatic(File tmpRoot) throws Exception {
        int[] v1 = Updater.parseSemverTag("v0.0.1");
        int[] v2 = Updater.parseSemverTag("v0.1.0");
        int[] v3 = Updater.parseSemverTag("v1.0.0");
        assertTrue(v1 != null && v2 != null && v3 != null, "valid semver tags parsed");
        assertTrue(Updater.parseSemverTag("0.0.1") == null, "tag without v rejected");
        assertTrue(Updater.parseSemverTag("v1.2") == null, "short tag rejected");
        assertTrue(Updater.parseSemverTag("v1.2.3-beta") == null, "prerelease suffix rejected");
        assertTrue(Updater.compareVersion(v1, v2) < 0, "0.0.1 < 0.1.0");
        assertTrue(Updater.compareVersion(v2, v3) < 0, "0.1.0 < 1.0.0");
        assertEquals(0, Updater.compareVersion(v1, new int[]{0, 0, 1}), "0.0.1 == 0.0.1");

        assertTrue(Updater.isAllowedDownloadUrl(Updater.ALLOWED_DOWNLOAD_PREFIX + "v0.0.2/app.apk"), "allowed prefix");
        assertTrue(!Updater.isAllowedDownloadUrl("https://evil.example/app.apk"), "evil URL rejected");
        assertTrue(!Updater.isAllowedDownloadUrl("http://github.com/YomiHub-Project/defect-list-app/releases/download/v0.0.2/app.apk"), "http rejected");

        String fakeHash = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        Map<String, String> sums = Updater.parseSha256Sums(
                "# comment\n"
                        + fakeHash.toUpperCase() + "  *./Yomi-DefectList-0.0.2.apk\n"
                        + "bad-line\n"
        );
        assertEquals(fakeHash, sums.get("Yomi-DefectList-0.0.2.apk"), "sha256sum parsed & lowercased");

        String releasesJson = "["
                + "{\"tag_name\":\"v9.9.9\",\"draft\":true,\"assets\":[]},"
                + "{\"tag_name\":\"v0.0.2-rc1\",\"draft\":false,\"prerelease\":true,\"assets\":[]},"
                + "{\"tag_name\":\"not-a-tag\",\"draft\":false,\"assets\":[]},"
                + "{\"tag_name\":\"v0.0.2\",\"draft\":false,\"prerelease\":false,\"name\":\"0.0.2\",\"body\":\"fix\",\"assets\":["
                + "{\"name\":\"Yomi-DefectList-0.0.2-unsigned.apk\",\"size\":100,\"browser_download_url\":\"" + Updater.ALLOWED_DOWNLOAD_PREFIX + "v0.0.2/Yomi-DefectList-0.0.2-unsigned.apk\"},"
                + "{\"name\":\"Yomi-DefectList-0.0.2.apk\",\"size\":200,\"browser_download_url\":\"" + Updater.ALLOWED_DOWNLOAD_PREFIX + "v0.0.2/Yomi-DefectList-0.0.2.apk\"},"
                + "{\"name\":\"SHA256SUMS.txt\",\"size\":80,\"browser_download_url\":\"" + Updater.ALLOWED_DOWNLOAD_PREFIX + "v0.0.2/SHA256SUMS.txt\"}"
                + "]}]";
        Updater.ReleaseInfo picked = Updater.pickLatestRelease(releasesJson, "0.0.1");
        assertTrue(picked != null, "picked v0.0.2");
        assertEquals("0.0.2", picked.version, "picked version 0.0.2");
        assertEquals("Yomi-DefectList-0.0.2.apk", picked.apkName, "prefers signed apk over unsigned");
        assertTrue(picked.sha256SumsUrl != null && picked.sha256SumsUrl.endsWith("SHA256SUMS.txt"), "found SHA256SUMS.txt");

        assertTrue(Updater.pickLatestRelease(releasesJson, "0.0.2") == null, "no update when on latest");

        File hashFile = new File(tmpRoot, "hash-test.bin");
        JsonStore.writeUtf8File(hashFile, "abc");
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                Updater.sha256Hex(hashFile), "sha256('abc')");
    }

    private static byte[] readAll(InputStream is) throws IOException {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) >= 0) {
                if (n > 0) {
                    baos.write(buf, 0, n);
                }
            }
            return baos.toByteArray();
        } finally {
            is.close();
        }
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
}
