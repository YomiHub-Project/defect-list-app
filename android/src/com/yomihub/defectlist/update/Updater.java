package com.yomihub.defectlist.update;

import com.yomihub.defectlist.core.MiniJson;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLException;

/**
 * Checks GitHub releases, downloads APK + SHA256SUMS.txt, and verifies SHA-256.
 * Never runs automatically and never installs automatically.
 */
public final class Updater {

    public static final String CURRENT_VERSION = "0.0.1";
    public static final String RELEASES_API =
            "https://api.github.com/repos/YomiHub-Project/defect-list-app/releases?per_page=20";
    public static final String ALLOWED_DOWNLOAD_PREFIX =
            "https://github.com/YomiHub-Project/defect-list-app/releases/download/";
    public static final String RELEASES_WEB_URL =
            "https://github.com/YomiHub-Project/defect-list-app/releases";

    private static final String[] ALLOWED_REDIRECT_PREFIXES = new String[]{
            ALLOWED_DOWNLOAD_PREFIX,
            "https://objects.githubusercontent.com/",
            "https://release-assets.githubusercontent.com/"
    };

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 15000;
    private static final int DOWNLOAD_READ_TIMEOUT_MS = 30000;
    private static final int MAX_REDIRECTS = 5;
    private static final int MAX_API_BYTES = 5 * 1024 * 1024;
    private static final int MAX_SUMS_BYTES = 1024 * 1024;
    private static final String USER_AGENT = "Yomi-DefectList-Android/" + CURRENT_VERSION;

    private static final Pattern SEMVER_TAG_PATTERN = Pattern.compile("^v(\\d+)\\.(\\d+)\\.(\\d+)$");
    private static final Pattern SHA256_LINE_PATTERN = Pattern.compile("^([0-9a-fA-F]{64})\\s+\\*?(.+)$");
    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    private Updater() {
    }

    public static class ReleaseInfo {
        public String tag;
        public String version;
        public String name;
        public String notes;
        public String apkName;
        public String apkUrl;
        public long apkSize;
        public String sha256SumsUrl;
        public String htmlUrl;
    }

    public static class CheckResult {
        public boolean success;
        public boolean updateAvailable;
        public ReleaseInfo release;
        public String message;
    }

    public static class DownloadResult {
        public boolean success;
        public File file;
        public String sha256;
        public String message;
    }

    public interface ProgressListener {
        void onProgress(long downloaded, long total, String status);
    }

    public static int[] parseSemverTag(String tag) {
        if (tag == null) {
            return null;
        }
        Matcher m = SEMVER_TAG_PATTERN.matcher(tag);
        if (!m.matches()) {
            return null;
        }
        try {
            int major = Integer.parseInt(m.group(1));
            int minor = Integer.parseInt(m.group(2));
            int patch = Integer.parseInt(m.group(3));
            return new int[]{major, minor, patch};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static int compareVersion(int[] a, int[] b) {
        if (a == null || b == null || a.length < 3 || b.length < 3) {
            throw new IllegalArgumentException("Version arrays must have length 3");
        }
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) {
                return a[i] < b[i] ? -1 : 1;
            }
        }
        return 0;
    }

    public static boolean isAllowedDownloadUrl(String url) {
        return url != null && url.startsWith(ALLOWED_DOWNLOAD_PREFIX);
    }

    private static boolean isAllowedRedirectUrl(String url) {
        if (url == null) {
            return false;
        }
        for (int i = 0; i < ALLOWED_REDIRECT_PREFIXES.length; i++) {
            if (url.startsWith(ALLOWED_REDIRECT_PREFIXES[i])) {
                return true;
            }
        }
        return false;
    }

    public static Map<String, String> parseSha256Sums(String text) {
        Map<String, String> result = new LinkedHashMap<String, String>();
        if (text == null || text.length() == 0) {
            return result;
        }
        String[] lines = text.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0 || line.startsWith("#")) {
                continue;
            }
            Matcher m = SHA256_LINE_PATTERN.matcher(line);
            if (!m.matches()) {
                continue;
            }
            String hash = m.group(1).toLowerCase(Locale.US);
            String filename = m.group(2).trim();
            if (filename.startsWith("./")) {
                filename = filename.substring(2);
            }
            if (filename.length() > 0) {
                result.put(filename, hash);
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    public static ReleaseInfo pickLatestRelease(String releasesJson, String currentVersion) {
        if (releasesJson == null || releasesJson.trim().length() == 0) {
            return null;
        }
        String normalizedCurrent = currentVersion != null ? currentVersion.trim() : CURRENT_VERSION;
        if (!normalizedCurrent.startsWith("v")) {
            normalizedCurrent = "v" + normalizedCurrent;
        }
        int[] currentParts = parseSemverTag(normalizedCurrent);
        if (currentParts == null) {
            throw new IllegalArgumentException("Invalid currentVersion: " + currentVersion);
        }

        Object parsed = MiniJson.parse(releasesJson);
        if (!(parsed instanceof List)) {
            throw new IllegalArgumentException("Releases JSON must be an array");
        }
        List<Object> releases = (List<Object>) parsed;

        ReleaseInfo best = null;
        int[] bestParts = currentParts;

        for (int i = 0; i < releases.size(); i++) {
            Object obj = releases.get(i);
            if (!(obj instanceof Map)) {
                continue;
            }
            Map<String, Object> map = (Map<String, Object>) obj;
            if (Boolean.TRUE.equals(map.get("draft"))) {
                continue;
            }
            if (Boolean.TRUE.equals(map.get("prerelease"))) {
                continue;
            }
            String tag = asString(map.get("tag_name"));
            int[] verParts = parseSemverTag(tag);
            if (verParts == null) {
                continue;
            }
            if (compareVersion(verParts, bestParts) <= 0) {
                continue;
            }

            String apkName = null;
            String apkUrl = null;
            long apkSize = 0L;
            int apkScore = -1;
            String sumsUrl = null;

            Object assetsObj = map.get("assets");
            if (assetsObj instanceof List) {
                List<Object> assets = (List<Object>) assetsObj;
                for (int j = 0; j < assets.size(); j++) {
                    Object assetObj = assets.get(j);
                    if (!(assetObj instanceof Map)) {
                        continue;
                    }
                    Map<String, Object> asset = (Map<String, Object>) assetObj;
                    String aName = asString(asset.get("name"));
                    String aUrl = asString(asset.get("browser_download_url"));
                    if (aName == null || aUrl == null || !isAllowedDownloadUrl(aUrl)) {
                        continue;
                    }
                    if ("SHA256SUMS.txt".equals(aName)) {
                        sumsUrl = aUrl;
                    } else if (sumsUrl == null && "SHA256SUMS.txt".equalsIgnoreCase(aName)) {
                        sumsUrl = aUrl;
                    } else if (aName.toLowerCase(Locale.US).endsWith(".apk")) {
                        String lowerName = aName.toLowerCase(Locale.US);
                        int score = 0;
                        if (!lowerName.contains("unsigned")) {
                            score += 2;
                        }
                        if (lowerName.contains("yomi-defect")) {
                            score += 1;
                        }
                        if (score > apkScore) {
                            apkScore = score;
                            apkName = aName;
                            apkUrl = aUrl;
                            apkSize = asLong(asset.get("size"));
                        }
                    }
                }
            }

            if (apkUrl == null) {
                continue;
            }

            ReleaseInfo info = new ReleaseInfo();
            info.tag = tag;
            info.version = tag.substring(1);
            info.name = asString(map.get("name"));
            if (info.name == null || info.name.trim().length() == 0) {
                info.name = tag;
            }
            info.notes = asString(map.get("body"));
            if (info.notes == null) {
                info.notes = "";
            }
            info.apkName = apkName;
            info.apkUrl = apkUrl;
            info.apkSize = apkSize;
            info.sha256SumsUrl = sumsUrl;
            String htmlUrl = asString(map.get("html_url"));
            info.htmlUrl = (htmlUrl != null && htmlUrl.startsWith("https://")) ? htmlUrl : RELEASES_WEB_URL;

            best = info;
            bestParts = verParts;
        }

        return best;
    }

    public static CheckResult checkForUpdate() {
        CheckResult result = new CheckResult();
        HttpsURLConnection conn = null;
        try {
            URL url = new URL(RELEASES_API);
            conn = (HttpsURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", USER_AGENT);

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_OK) {
                String body = readUtf8Limited(conn.getInputStream(), MAX_API_BYTES);
                Object parsed = MiniJson.parse(body);
                if (parsed instanceof List && ((List<?>) parsed).isEmpty()) {
                    result.success = true;
                    result.updateAvailable = false;
                    result.message = "Chưa có bản phát hành nào trên GitHub.";
                    return result;
                }
                ReleaseInfo latest = pickLatestRelease(body, CURRENT_VERSION);
                result.success = true;
                if (latest == null) {
                    result.updateAvailable = false;
                    result.message = "Bạn đang dùng phiên bản mới nhất (" + CURRENT_VERSION + ").";
                } else {
                    result.updateAvailable = true;
                    result.release = latest;
                    result.message = "Có phiên bản mới: " + latest.version;
                }
                return result;
            }
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                result.message = "Chưa có bản phát hành trên GitHub (HTTP 404).";
                return result;
            }
            if (code == HttpURLConnection.HTTP_FORBIDDEN) {
                result.message = "GitHub tạm giới hạn lượt truy cập (HTTP 403). Vui lòng thử lại sau.";
                return result;
            }
            result.message = "Không kiểm tra được cập nhật (HTTP " + code + ").";
            return result;
        } catch (SSLException e) {
            result.message = "Lỗi kết nối bảo mật (TLS/SSL). Kiểm tra ngày giờ thiết bị và mạng.";
            return result;
        } catch (UnknownHostException e) {
            result.message = "Không có kết nối mạng hoặc không phân giải được máy chủ.";
            return result;
        } catch (SocketTimeoutException e) {
            result.message = "Hết thời gian chờ khi kết nối tới GitHub.";
            return result;
        } catch (ConnectException e) {
            result.message = "Không thể kết nối tới GitHub.";
            return result;
        } catch (Exception e) {
            result.message = "Lỗi khi kiểm tra cập nhật: " + safeMessage(e);
            return result;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    public static DownloadResult downloadAndVerify(ReleaseInfo info, File destDir, ProgressListener listener) {
        DownloadResult result = new DownloadResult();
        if (info == null) {
            result.message = "Thông tin bản phát hành trống.";
            return result;
        }
        if (!isSafeApkName(info.apkName)) {
            result.message = "Tên tệp APK không hợp lệ.";
            return result;
        }
        if (!isAllowedDownloadUrl(info.apkUrl)) {
            result.message = "Đường dẫn tải APK không nằm trong nguồn được phép.";
            return result;
        }
        if (!isAllowedDownloadUrl(info.sha256SumsUrl)) {
            result.message = "Bản phát hành thiếu SHA256SUMS.txt hợp lệ. Đã hủy tải để đảm bảo an toàn.";
            return result;
        }
        if (destDir == null) {
            result.message = "Thư mục lưu tệp tải về không hợp lệ.";
            return result;
        }
        if (!destDir.exists() && !destDir.mkdirs()) {
            result.message = "Không thể tạo thư mục lưu tệp cập nhật.";
            return result;
        }

        File partFile = new File(destDir, info.apkName + ".part");
        File finalFile = new File(destDir, info.apkName);
        if (partFile.exists()) {
            partFile.delete();
        }

        HttpsURLConnection sumsConn = null;
        HttpsURLConnection apkConn = null;
        FileOutputStream fos = null;
        InputStream in = null;
        try {
            notifyListener(listener, 0L, 0L, "Đang tải tệp kiểm tra SHA256SUMS.txt...");
            sumsConn = openSafeHttps(info.sha256SumsUrl, READ_TIMEOUT_MS);
            int sumsCode = sumsConn.getResponseCode();
            if (sumsCode != HttpURLConnection.HTTP_OK) {
                result.message = "Không tải được SHA256SUMS.txt (HTTP " + sumsCode + ").";
                return result;
            }
            String sumsText = readUtf8Limited(sumsConn.getInputStream(), MAX_SUMS_BYTES);
            sumsConn.disconnect();
            sumsConn = null;

            Map<String, String> sums = parseSha256Sums(sumsText);
            String expectedHash = sums.get(info.apkName);
            if (expectedHash == null || expectedHash.length() != 64) {
                result.message = "Không tìm thấy mã SHA-256 cho " + info.apkName + " trong SHA256SUMS.txt.";
                return result;
            }

            notifyListener(listener, 0L, info.apkSize, "Đang tải " + info.apkName + "...");
            apkConn = openSafeHttps(info.apkUrl, DOWNLOAD_READ_TIMEOUT_MS);
            int apkCode = apkConn.getResponseCode();
            if (apkCode != HttpURLConnection.HTTP_OK) {
                result.message = "Không tải được tệp APK (HTTP " + apkCode + ").";
                return result;
            }

            long contentLength = apkConn.getContentLength();
            long total = contentLength > 0 ? contentLength : info.apkSize;

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            in = apkConn.getInputStream();
            fos = new FileOutputStream(partFile);
            byte[] buf = new byte[16384];
            long downloaded = 0L;
            long lastNotifyBytes = 0L;
            long lastNotifyTime = 0L;
            int read;
            while ((read = in.read(buf)) != -1) {
                fos.write(buf, 0, read);
                digest.update(buf, 0, read);
                downloaded += read;
                long now = System.currentTimeMillis();
                if (listener != null && (downloaded - lastNotifyBytes >= 65536L || now - lastNotifyTime >= 150L)) {
                    lastNotifyBytes = downloaded;
                    lastNotifyTime = now;
                    notifyListener(listener, downloaded, total, "Đang tải " + info.apkName + "...");
                }
            }
            fos.flush();
            fos.getFD().sync();
            fos.close();
            fos = null;
            in.close();
            in = null;
            apkConn.disconnect();
            apkConn = null;

            notifyListener(listener, downloaded, total > 0 ? total : downloaded, "Đang kiểm tra SHA-256...");
            String actualHash = bytesToHex(digest.digest());
            if (!expectedHash.equalsIgnoreCase(actualHash)) {
                safeDelete(partFile);
                safeDelete(finalFile);
                result.message = "Mã SHA-256 không khớp. Đã xóa tệp tải về để đảm bảo an toàn.";
                return result;
            }

            if (finalFile.exists() && !finalFile.delete()) {
                safeDelete(partFile);
                result.message = "Không thể thay thế tệp APK cũ.";
                return result;
            }
            if (!partFile.renameTo(finalFile)) {
                safeDelete(partFile);
                result.message = "Không thể lưu tệp APK sau khi xác minh.";
                return result;
            }

            notifyListener(listener, downloaded, downloaded, "Tải về và xác minh hoàn tất.");
            result.success = true;
            result.file = finalFile;
            result.sha256 = actualHash;
            result.message = "Đã tải và xác minh SHA-256 thành công.";
            return result;
        } catch (SSLException e) {
            safeDelete(partFile);
            result.message = "Lỗi kết nối bảo mật (TLS/SSL) khi tải cập nhật.";
            return result;
        } catch (SecurityException e) {
            safeDelete(partFile);
            result.message = "Chặn kết nối không an toàn: " + safeMessage(e);
            return result;
        } catch (UnknownHostException e) {
            safeDelete(partFile);
            result.message = "Mất kết nối mạng khi tải bản cập nhật.";
            return result;
        } catch (SocketTimeoutException e) {
            safeDelete(partFile);
            result.message = "Hết thời gian chờ khi tải bản cập nhật.";
            return result;
        } catch (Exception e) {
            safeDelete(partFile);
            result.message = "Lỗi khi tải bản cập nhật: " + safeMessage(e);
            return result;
        } finally {
            closeQuietly(fos);
            closeQuietly(in);
            if (sumsConn != null) {
                sumsConn.disconnect();
            }
            if (apkConn != null) {
                apkConn.disconnect();
            }
        }
    }

    public static String sha256Hex(File file) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 unavailable", e);
        }
        FileInputStream fis = null;
        DigestInputStream dis = null;
        try {
            fis = new FileInputStream(file);
            dis = new DigestInputStream(fis, digest);
            byte[] buf = new byte[16384];
            while (dis.read(buf) != -1) {
                // streaming hash
            }
            return bytesToHex(digest.digest());
        } finally {
            closeQuietly(dis);
            closeQuietly(fis);
        }
    }

    private static HttpsURLConnection openSafeHttps(String initialUrl, int readTimeoutMs) throws IOException {
        if (!isAllowedDownloadUrl(initialUrl)) {
            throw new SecurityException("URL outside allowed download prefix");
        }
        String currentUrl = initialUrl;
        for (int hops = 0; hops <= MAX_REDIRECTS; hops++) {
            URL url = new URL(currentUrl);
            if (!"https".equalsIgnoreCase(url.getProtocol())) {
                throw new SecurityException("Non-HTTPS protocol rejected");
            }
            if (url.getUserInfo() != null) {
                throw new SecurityException("URL userinfo rejected");
            }
            HttpsURLConnection conn = (HttpsURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(readTimeoutMs);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", USER_AGENT);

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307
                    || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (location == null || location.trim().length() == 0) {
                    throw new IOException("Redirect without Location header");
                }
                URL resolved = new URL(url, location.trim());
                String nextUrl = resolved.toString();
                if (!isAllowedRedirectUrl(nextUrl)) {
                    throw new SecurityException("Redirect target is not allowed");
                }
                currentUrl = nextUrl;
                continue;
            }
            return conn;
        }
        throw new IOException("Too many redirects");
    }

    private static String readUtf8Limited(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int total = 0;
        int read;
        try {
            while ((read = in.read(buf)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new IOException("Response exceeds size limit");
                }
                out.write(buf, 0, read);
            }
            return new String(out.toByteArray(), UTF_8);
        } finally {
            closeQuietly(in);
        }
    }

    private static boolean isSafeApkName(String name) {
        if (name == null || name.length() == 0) {
            return false;
        }
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0 || name.indexOf('\0') >= 0) {
            return false;
        }
        if (name.contains("..")) {
            return false;
        }
        return name.toLowerCase(Locale.US).endsWith(".apk");
    }

    private static void notifyListener(ProgressListener listener, long downloaded, long total, String status) {
        if (listener != null) {
            listener.onProgress(downloaded, total, status);
        }
    }

    private static void safeDelete(File f) {
        if (f != null && f.exists()) {
            f.delete();
        }
    }

    private static void closeQuietly(InputStream in) {
        if (in != null) {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static void closeQuietly(FileOutputStream out) {
        if (out != null) {
            try {
                out.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static String asString(Object o) {
        return o instanceof String ? (String) o : null;
    }

    private static long asLong(Object o) {
        if (o instanceof Long) {
            return ((Long) o).longValue();
        }
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        return 0L;
    }

    private static String safeMessage(Throwable t) {
        String msg = t != null ? t.getMessage() : null;
        return (msg != null && msg.length() > 0) ? msg : t.getClass().getSimpleName();
    }

    private static String bytesToHex(byte[] bytes) {
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xFF;
            out[i * 2] = HEX_CHARS[v >>> 4];
            out[i * 2 + 1] = HEX_CHARS[v & 0x0F];
        }
        return new String(out);
    }
}
