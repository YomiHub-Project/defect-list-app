package com.yomihub.defectlist.core;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Domain model and pure business logic for Yomi-Defect List App.
 */
public final class Model {

    public static final String STATUS_PENDING = "Chưa xử lý";
    public static final String STATUS_DONE = "Đã xử lý";
    public static final String STATUS_PASS = "Tái kiểm đạt";
    public static final String STATUS_FAIL = "Tái kiểm chưa đạt";

    public static final String[] STATUSES = {
            STATUS_PENDING,
            STATUS_DONE,
            STATUS_PASS,
            STATUS_FAIL
    };

    public static final String[] DEFAULT_CONTRACTORS = {
            "Văn Lang",
            "Avalno",
            "Gia An",
            "Nhà thầu khác"
    };

    private static final Locale VI_LOCALE = new Locale("vi", "VN");

    private Model() {
    }

    public static class PhotoRef {
        public String id;
        public String date;
        public String file;

        public PhotoRef() {
        }

        public PhotoRef(String id, String date, String file) {
            this.id = id;
            this.date = date;
            this.file = file;
        }
    }

    public static class DefectItem {
        public String id;
        public int number;
        public String text;
        public String status;
        public String contractor;
        public String note;
        public List<PhotoRef> before = new ArrayList<PhotoRef>();
        public List<PhotoRef> after = new ArrayList<PhotoRef>();
        public String reviewDate;

        public String code() {
            return String.format(Locale.US, "DF%03d", Integer.valueOf(number));
        }
    }

    public static class Room {
        public String id;
        public String name;
        public String date;
        public String draft;
        public int next;
        public List<DefectItem> items = new ArrayList<DefectItem>();
    }

    public static class Project {
        public String id;
        public String name;
        public List<Room> rooms = new ArrayList<Room>();
    }

    public static class AppState {
        public int version = 1;
        public List<Project> projects = new ArrayList<Project>();
        public String projectId;
        public String roomId;
    }

    public static class Stats {
        public int total;
        public int pictured;
        public int done;
        public int passed;

        public int progressPercent() {
            if (total <= 0) {
                return 0;
            }
            return Math.round((done + passed) * 100f / total);
        }
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    public static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static String timestampForFilename() {
        return new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
    }

    public static Room makeRoom(String name) {
        Room r = new Room();
        r.id = newId();
        r.name = name == null ? "" : name;
        r.date = today();
        r.draft = "";
        r.next = 1;
        r.items = new ArrayList<DefectItem>();
        return r;
    }

    public static Project makeProject(String name) {
        Project p = new Project();
        p.id = newId();
        p.name = name == null ? "" : name;
        p.rooms = new ArrayList<Room>();
        p.rooms.add(makeRoom("Khu vực chung"));
        return p;
    }

    public static AppState freshState() {
        AppState s = new AppState();
        s.version = 1;
        Project p = makeProject("Dự án mẫu");
        s.projects.add(p);
        s.projectId = p.id;
        s.roomId = p.rooms.get(0).id;
        return s;
    }

    public static boolean isValidStatus(String s) {
        if (s == null) {
            return false;
        }
        for (int i = 0; i < STATUSES.length; i++) {
            if (STATUSES[i].equals(s)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isReviewStatus(String s) {
        return STATUS_PASS.equals(s) || STATUS_FAIL.equals(s);
    }

    public static Project currentProject(AppState s) {
        if (s == null || s.projects == null || s.projects.isEmpty()) {
            return null;
        }
        if (s.projectId != null) {
            for (Project p : s.projects) {
                if (p != null && s.projectId.equals(p.id)) {
                    return p;
                }
            }
        }
        return s.projects.get(0);
    }

    public static Room currentRoom(AppState s) {
        Project p = currentProject(s);
        if (p == null || p.rooms == null || p.rooms.isEmpty()) {
            return null;
        }
        if (s.roomId != null) {
            for (Room r : p.rooms) {
                if (r != null && s.roomId.equals(r.id)) {
                    return r;
                }
            }
        }
        return p.rooms.get(0);
    }

    public static int addLines(Room r, String rawText) {
        if (r == null || rawText == null) {
            return 0;
        }
        String[] parts = rawText.split("\\r?\\n");
        int added = 0;
        for (int i = 0; i < parts.length; i++) {
            String line = parts[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            DefectItem item = new DefectItem();
            item.id = newId();
            item.number = r.next++;
            item.text = line;
            item.status = STATUS_PENDING;
            item.contractor = "";
            item.note = "";
            item.reviewDate = "";
            item.before = new ArrayList<PhotoRef>();
            item.after = new ArrayList<PhotoRef>();
            r.items.add(item);
            added++;
        }
        if (added > 0) {
            r.draft = "";
        }
        return added;
    }

    public static List<DefectItem> filterItems(Room r, String query, String filter) {
        List<DefectItem> out = new ArrayList<DefectItem>();
        if (r == null || r.items == null) {
            return out;
        }
        String q = query == null ? "" : query.trim().toLowerCase(VI_LOCALE);
        String f = (filter == null || filter.isEmpty()) ? "all" : filter;

        for (DefectItem item : r.items) {
            if (item == null) {
                continue;
            }
            if (!q.isEmpty()) {
                String haystack = (safe(item.text) + " " + safe(item.contractor)
                        + " " + safe(item.note) + " " + safe(item.code()))
                        .toLowerCase(VI_LOCALE);
                if (!haystack.contains(q)) {
                    continue;
                }
            }
            if ("all".equals(f)) {
                out.add(item);
            } else if ("noPhoto".equals(f)) {
                int photoCount = (item.before == null ? 0 : item.before.size())
                        + (item.after == null ? 0 : item.after.size());
                if (photoCount == 0) {
                    out.add(item);
                }
            } else if (f.equals(item.status)) {
                out.add(item);
            }
        }
        return out;
    }

    public static Stats computeStats(Room r) {
        Stats st = new Stats();
        if (r == null || r.items == null) {
            return st;
        }
        for (DefectItem item : r.items) {
            if (item == null) {
                continue;
            }
            st.total++;
            int photoCount = (item.before == null ? 0 : item.before.size())
                    + (item.after == null ? 0 : item.after.size());
            if (photoCount > 0) {
                st.pictured++;
            }
            if (STATUS_DONE.equals(item.status)) {
                st.done++;
            } else if (STATUS_PASS.equals(item.status)) {
                st.passed++;
            }
        }
        return st;
    }

    public static Set<String> collectPhotoFiles(AppState s) {
        Set<String> files = new LinkedHashSet<String>();
        if (s == null || s.projects == null) {
            return files;
        }
        for (Project p : s.projects) {
            if (p == null || p.rooms == null) {
                continue;
            }
            for (Room r : p.rooms) {
                if (r == null || r.items == null) {
                    continue;
                }
                for (DefectItem item : r.items) {
                    if (item == null) {
                        continue;
                    }
                    collectRefs(item.before, files);
                    collectRefs(item.after, files);
                }
            }
        }
        return files;
    }

    private static void collectRefs(List<PhotoRef> refs, Set<String> out) {
        if (refs == null) {
            return;
        }
        for (PhotoRef ref : refs) {
            if (ref != null && ref.file != null && !ref.file.isEmpty()) {
                out.add(ref.file);
            }
        }
    }

    public static AppState deepCopy(AppState s) {
        if (s == null) {
            return null;
        }
        AppState copy = new AppState();
        copy.version = s.version;
        copy.projectId = s.projectId;
        copy.roomId = s.roomId;
        copy.projects = new ArrayList<Project>();
        if (s.projects != null) {
            for (Project p : s.projects) {
                if (p == null) {
                    continue;
                }
                Project pc = new Project();
                pc.id = p.id;
                pc.name = p.name;
                pc.rooms = new ArrayList<Room>();
                if (p.rooms != null) {
                    for (Room r : p.rooms) {
                        if (r == null) {
                            continue;
                        }
                        Room rc = new Room();
                        rc.id = r.id;
                        rc.name = r.name;
                        rc.date = r.date;
                        rc.draft = r.draft;
                        rc.next = r.next;
                        rc.items = new ArrayList<DefectItem>();
                        if (r.items != null) {
                            for (DefectItem item : r.items) {
                                if (item == null) {
                                    continue;
                                }
                                DefectItem ic = new DefectItem();
                                ic.id = item.id;
                                ic.number = item.number;
                                ic.text = item.text;
                                ic.status = item.status;
                                ic.contractor = item.contractor;
                                ic.note = item.note;
                                ic.reviewDate = item.reviewDate;
                                ic.before = copyPhotoList(item.before);
                                ic.after = copyPhotoList(item.after);
                                rc.items.add(ic);
                            }
                        }
                        pc.rooms.add(rc);
                    }
                }
                copy.projects.add(pc);
            }
        }
        return copy;
    }

    private static List<PhotoRef> copyPhotoList(List<PhotoRef> src) {
        List<PhotoRef> out = new ArrayList<PhotoRef>();
        if (src == null) {
            return out;
        }
        for (PhotoRef ref : src) {
            if (ref == null) {
                continue;
            }
            out.add(new PhotoRef(ref.id, ref.date, ref.file));
        }
        return out;
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
