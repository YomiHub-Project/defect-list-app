package com.yomihub.defectlist.core;

import java.io.File;

/**
 * Generates collision-free report and backup filenames matching SPEC_0.0.1.
 */
public final class FileNaming {

    private FileNaming() {
    }

    public static File nextReportFile(File dir, String dateYmd, String ext) {
        String cleanExt = ext == null ? "" : ext.trim();
        if (cleanExt.startsWith(".")) {
            cleanExt = cleanExt.substring(1);
        }
        String cleanDate = sanitizeDate(dateYmd);
        String base = "Defect-list-" + cleanDate;
        return nextAvailable(dir, base, "." + cleanExt);
    }

    public static File nextBackupFile(File dir, String dateYmd) {
        String cleanDate = sanitizeDate(dateYmd);
        String base = "Defect-list-backup-" + cleanDate;
        return nextAvailable(dir, base, ".json");
    }

    private static String sanitizeDate(String dateYmd) {
        if (dateYmd == null || dateYmd.trim().isEmpty()) {
            return Model.today();
        }
        return Escaper.safeFilenamePart(dateYmd.trim());
    }

    private static File nextAvailable(File dir, String base, String suffix) {
        File first = new File(dir, base + suffix);
        if (!first.exists()) {
            return first;
        }
        int n = 2;
        while (true) {
            File candidate = new File(dir, base + "-" + n + suffix);
            if (!candidate.exists()) {
                return candidate;
            }
            n++;
        }
    }
}
