package org.vera20k;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FilterOutputStream;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Properties;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Builds a shareable archive from the user-managed engine logs. */
final class DiagnosticLogArchive {
    private static final String EXPORT_DIRECTORY = "diagnostic-exports";
    static final long MAX_ARCHIVE_BYTES = 16L * 1024 * 1024;
    private static final long MAX_ENGINE_LOG_BYTES = 2L * 1024 * 1024;
    private static final long MAX_CRASH_REPORT_BYTES = 1024L * 1024;
    private static final long MAX_STARTUP_REPORT_BYTES = 2L * 1024 * 1024;
    private static final long MAX_ANDROID_LOGCAT_BYTES = 2L * 1024 * 1024;
    private static final long MAX_DIAGNOSTIC_SUMMARY_BYTES = 512L * 1024;
    private static final long MAX_PREFLIGHT_BYTES = 256L * 1024;
    private static final long MAX_PERF_CSV_BYTES = 8L * 1024 * 1024;
    private static final long MAX_SESSION_MANIFEST_BYTES = 4L * 1024;

    private DiagnosticLogArchive() {}

    static ExportBundle create(File filesDir, File cacheDir, String report) throws IOException {
        return create(filesDir, cacheDir, report, "Android logcat was not captured.");
    }

    static ExportBundle create(File filesDir, File cacheDir, String report, String androidLogcat)
            throws IOException {
        return create(filesDir, cacheDir, report, androidLogcat, "");
    }

    static ExportBundle create(
            File filesDir,
            File cacheDir,
            String report,
            String androidLogcat,
            String startupDiagnostics) throws IOException {
        return create(filesDir, cacheDir, report, androidLogcat, startupDiagnostics, false);
    }

    static synchronized ExportBundle create(
            File filesDir,
            File cacheDir,
            String report,
            String androidLogcat,
            String startupDiagnostics,
            boolean fullHistory) throws IOException {
        File exportDirectory = new File(cacheDir, EXPORT_DIRECTORY).getCanonicalFile();
        if (!exportDirectory.isDirectory() && !exportDirectory.mkdirs()) {
            throw new IOException("Could not create diagnostic export directory");
        }
        pruneGeneratedExports(exportDirectory);

        List<File> children = regularDirectChildren(new File(filesDir, "Logs"));
        File logDirectory = new File(filesDir, "Logs");
        File sessionManifest = regularFile(
                new File(new File(filesDir, "perf"), "current-session.properties"));
        List<PerfEntry> perfCsvs = fullHistory
                ? retainedPerfHistory(new File(filesDir, "perf"))
                : onlyCurrentPerfCsv(new File(filesDir, "perf"));
        List<String> currentLogNames = currentSessionEngineLogNames(logDirectory, sessionManifest);
        List<File> logs = currentLogNames.stream()
                .map(name -> findDirectChild(children, name))
                .filter(file -> file != null)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        if (fullHistory && logs.size() < 3) {
            children.stream()
                    .filter(file -> isCampaignEngineLog(file.getName()))
                    .filter(file -> !currentLogNames.contains(file.getName()))
                    .sorted(Comparator.comparingLong(File::lastModified).reversed())
                    .limit(3 - logs.size())
                    .forEach(logs::add);
        }
        children.stream().filter(file -> file.getName().equals("launcher-preflight-latest.txt"))
                .forEach(logs::add);
        List<File> crashReports = new ArrayList<>();
        children.stream().filter(DiagnosticLogArchive::isCrashReport)
                .sorted(Comparator.comparingLong(File::lastModified).reversed())
                .limit(fullHistory ? 5 : 2).forEach(crashReports::add);
        File panicReport = regularFile(new File(filesDir, "except.txt"));
        String fileName = String.format(
                Locale.ROOT,
                "full-diagnostics-%d-%s.zip",
                System.currentTimeMillis(),
                Long.toUnsignedString(System.nanoTime()));
        File archive = new File(exportDirectory, fileName);
        File partial = new File(exportDirectory, fileName + ".partial");

        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(
                new SizeLimitedOutputStream(new FileOutputStream(partial), MAX_ARCHIVE_BYTES)))) {
            putText(zip, "diagnostics.txt", report, MAX_DIAGNOSTIC_SUMMARY_BYTES);
            putText(zip, "android-logcat.txt", androidLogcat, MAX_ANDROID_LOGCAT_BYTES);
            if (hasText(startupDiagnostics)) {
                putText(zip, "startup-diagnostics.txt", startupDiagnostics, MAX_STARTUP_REPORT_BYTES);
            }
            putText(zip, "contents.txt",
                    contentsReport(logs, currentLogNames, crashReports, panicReport,
                            startupDiagnostics, perfCsvs, fullHistory),
                    MAX_DIAGNOSTIC_SUMMARY_BYTES);
            if (sessionManifest != null) {
                putBoundedFile(zip, "session/current-session.properties", sessionManifest,
                        MAX_SESSION_MANIFEST_BYTES);
            }
            for (PerfEntry perfCsv : perfCsvs) {
                String archivePath = perfCsv.currentSession
                        ? "perf/" + perfCsv.file.getName()
                        : "perf/legacy-unknown/" + perfCsv.file.getName();
                putBoundedFile(zip, archivePath, perfCsv.file, MAX_PERF_CSV_BYTES);
            }
            for (File log : logs) {
                long limit = log.getName().equals("launcher-preflight-latest.txt")
                        ? MAX_PREFLIGHT_BYTES : MAX_ENGINE_LOG_BYTES;
                String archivePath = log.getName().equals("launcher-preflight-latest.txt")
                        || currentLogNames.contains(log.getName())
                        ? "logs/" + log.getName()
                        : "logs/legacy-unknown/" + log.getName();
                putBoundedFile(zip, archivePath, log, limit);
            }
            if (panicReport != null) {
                putBoundedFile(zip, "crash/except.txt", panicReport, MAX_CRASH_REPORT_BYTES);
            }
            for (File crashReport : crashReports) {
                putBoundedFile(zip, "crash/" + crashReport.getName(), crashReport, MAX_CRASH_REPORT_BYTES);
            }
        } catch (IOException error) {
            // Do not leave a partial archive that could be shared as complete.
            partial.delete();
            throw error;
        }

        if (!partial.renameTo(archive)) {
            partial.delete();
            throw new IOException("Could not finalize diagnostic ZIP");
        }
        return new ExportBundle(archive, logs.size(), panicReport != null);
    }

    static File resolveShareableArchive(File cacheDir, String name) throws FileNotFoundException {
        if (name == null || !name.matches("full-diagnostics-[0-9]+-[0-9]+\\.zip")) {
            throw new FileNotFoundException("Invalid diagnostic archive name");
        }
        try {
            File exportDirectory = new File(cacheDir, EXPORT_DIRECTORY).getCanonicalFile();
            File archive = new File(exportDirectory, name).getCanonicalFile();
            if (!exportDirectory.equals(archive.getParentFile())
                    || !archive.isFile()
                    || Files.isSymbolicLink(archive.toPath())) {
                throw new FileNotFoundException("Diagnostic archive is not available");
            }
            return archive;
        } catch (IOException error) {
            FileNotFoundException missing = new FileNotFoundException("Diagnostic archive is not available");
            missing.initCause(error);
            throw missing;
        }
    }

    static int clearGeneratedDiagnostics(File filesDir, File cacheDir) throws IOException {
        File perfDirectory = new File(filesDir, "perf");
        File manifest = regularFile(new File(perfDirectory, "current-session.properties"));
        if (manifest != null) {
            Properties session = readSessionProperties(manifest);
            if ("active".equals(session.getProperty("status"))) {
                String id = session.getProperty("session_id", "");
                String[] parts = id.split("-", -1);
                boolean processAlive = parts.length == 2 && parts[1].matches("[0-9]+")
                        && new File("/proc/" + parts[1]).isDirectory();
                if (processAlive) {
                    throw new IOException("Close the running game before clearing its diagnostics.");
                }
            }
        }
        int removed = deleteOwned(new File(filesDir, "Logs"), name ->
                name.equals("ra2.log") || name.matches("ra2\\.log\\.[0-9]+")
                        || name.matches("ra2-[0-9]{8}T[0-9]{6}Z(?:-[0-9]+)?\\.log\\.gz")
                        || name.matches("\\.ra2-legacy-[0-9]+-[0-9]+\\.partial")
                        || name.equals("launcher-preflight-latest.txt"));
        removed += deleteOwned(perfDirectory, name -> name.matches("perf-[0-9]+-[0-9]+\\.csv")
                || name.equals("current-session.properties")
                || name.equals("current-session.properties.partial"));
        removed += deleteOwned(filesDir, name -> name.equals("except.txt")
                || name.equals("crash-report.txt") || name.equals("anr.txt")
                || name.equals("tombstone.txt") || name.matches("hs_err_pid[0-9]+\\.log"));
        removed += deleteOwned(new File(cacheDir, EXPORT_DIRECTORY), name ->
                name.matches("full-diagnostics-[0-9]+-[0-9]+\\.zip(\\.partial)?"));
        return removed;
    }

    private static int deleteOwned(File directory, java.util.function.Predicate<String> owned)
            throws IOException {
        File canonicalDirectory = directory.getCanonicalFile();
        File[] children = directory.listFiles();
        if (children == null) return 0;
        int removed = 0;
        for (File child : children) {
            if (owned.test(child.getName()) && child.isFile()
                    && !Files.isSymbolicLink(child.toPath())
                    && canonicalDirectory.equals(child.getCanonicalFile().getParentFile())) {
                if (!child.delete()) throw new IOException("Could not clear a generated diagnostic file");
                removed++;
            }
        }
        return removed;
    }

    private static List<File> regularDirectChildren(File directory) throws IOException {
        List<File> result = new ArrayList<>();
        File canonicalDirectory = directory.getCanonicalFile();
        File[] children = directory.listFiles();
        if (children != null) {
            for (File child : children) {
                File canonicalChild = child.getCanonicalFile();
                if (child.isFile()
                        && !Files.isSymbolicLink(child.toPath())
                        && canonicalDirectory.equals(canonicalChild.getParentFile())
                        && !isArchiveOrPartial(child.getName())) {
                    result.add(child);
                }
            }
        }
        result.sort(Comparator.comparing(File::getName));
        return result;
    }

    private static boolean isArchiveOrPartial(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".zip") || lower.endsWith(".partial")
                || lower.contains("full-diagnostics-");
    }

    /** Retain only files this exporter owns; pending user exports live elsewhere. */
    private static void pruneGeneratedExports(File directory) throws IOException {
        File[] children = directory.listFiles();
        if (children == null) return;
        File canonicalDirectory = directory.getCanonicalFile();
        List<File> exports = new ArrayList<>();
        for (File child : children) {
            if (child.getName().matches("full-diagnostics-[0-9]+-[0-9]+\\.zip")
                    && child.isFile()
                    && !Files.isSymbolicLink(child.toPath())
                    && canonicalDirectory.equals(child.getCanonicalFile().getParentFile())) {
                exports.add(child);
            }
        }
        exports.sort(Comparator.comparingLong(File::lastModified).reversed());
        long retained = 0;
        boolean keptOne = false;
        for (File export : exports) {
            if (!keptOne && export.length() <= 8L * 1024 * 1024
                    && retained + export.length() <= 8L * 1024 * 1024) {
                keptOne = true;
                retained += export.length();
            } else if (!export.delete()) {
                throw new IOException("Could not remove an old generated diagnostics archive");
            }
        }
        for (File child : children) {
            if (child.getName().matches("full-diagnostics-[0-9]+-[0-9]+\\.zip\\.partial")
                    && child.isFile()
                    && !Files.isSymbolicLink(child.toPath())
                    && canonicalDirectory.equals(child.getCanonicalFile().getParentFile())
                    && !child.delete()) {
                throw new IOException("Could not remove an incomplete diagnostics archive");
            }
        }
    }

    private static List<String> currentSessionEngineLogNames(File directory, File manifest)
            throws IOException {
        if (manifest == null) return List.of();
        Properties session = readSessionProperties(manifest);
        String id = session.getProperty("session_id", "");
        String status = session.getProperty("status", "");
        if (!id.matches("[0-9]+-[0-9]+")
                || !(status.equals("active") || status.equals("completed") || status.equals("interrupted"))
                || !"ra2.log".equals(session.getProperty("log_file", ""))) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        if (regularFile(new File(directory, "ra2.log")) != null) names.add("ra2.log");
        String archives = session.getProperty("log_archives", "");
        for (String name : archives.split(",")) {
            if (name.matches("ra2-[0-9]{8}T[0-9]{6}Z(?:-[0-9]+)?\\.log\\.gz")
                    && regularFile(new File(directory, name)) != null
                    && !names.contains(name)) {
                names.add(name);
            }
        }
        if (names.size() > 3) return names.subList(names.size() - 3, names.size());
        return names;
    }

    private static File findDirectChild(List<File> children, String name) {
        for (File child : children) if (child.getName().equals(name)) return child;
        return null;
    }

    private static boolean isCampaignEngineLog(String name) {
        if (isArchiveOrPartial(name)) return false;
        if (name.equals("ra2.log")) return true;
        if (name.matches("ra2-[0-9]{8}T[0-9]{6}Z(?:-[0-9]+)?\\.log\\.gz")) return true;
        String prefix = "ra2.log.";
        if (!name.startsWith(prefix)) return false;
        String rotation = name.substring(prefix.length());
        return !rotation.isEmpty() && rotation.chars().allMatch(Character::isDigit);
    }

    private static boolean isCrashReport(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        if (isArchiveOrPartial(name)) return false;
        return name.equals("crash-report.txt") || name.equals("anr.txt")
                || name.equals("tombstone.txt") || name.matches("hs_err_pid[0-9]+\\.log");
    }

    private static File regularFile(File file) throws IOException {
        if (!file.isFile() || Files.isSymbolicLink(file.toPath())) {
            return null;
        }
        File canonical = file.getCanonicalFile();
        return file.getParentFile().getCanonicalFile().equals(canonical.getParentFile())
                ? file : null;
    }

    private static List<PerfEntry> onlyCurrentPerfCsv(File directory) throws IOException {
        File current = currentSessionPerfCsv(directory);
        return current == null ? List.of() : List.of(new PerfEntry(current, true));
    }

    static File currentSessionPerfCsv(File directory) throws IOException {
        File manifest = regularFile(new File(directory, "current-session.properties"));
        if (manifest == null) return null;
        Properties session = readSessionProperties(manifest);
        String id = session.getProperty("session_id", "");
        String status = session.getProperty("status", "");
        String name = session.getProperty("perf_csv", "");
        if (!id.matches("[0-9]+-[0-9]+")
                || !(status.equals("active") || status.equals("completed") || status.equals("interrupted"))
                || !name.matches("perf-[0-9]+-[0-9]+\\.csv")) {
            return null;
        }
        String sessionPid = id.substring(id.lastIndexOf('-') + 1);
        String csvPid = name.substring(0, name.length() - 4);
        csvPid = csvPid.substring(csvPid.lastIndexOf('-') + 1);
        if (!sessionPid.equals(csvPid)) return null;
        return regularDirectChildren(directory).stream()
                .filter(file -> file.getName().equals(name))
                .findFirst().orElse(null);
    }

    private static Properties readSessionProperties(File manifest) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(512);
        try (InputStream input = new FileInputStream(manifest)) {
            byte[] buffer = new byte[512];
            int count;
            while ((count = input.read(buffer, 0,
                    Math.min(buffer.length, 4097 - bytes.size()))) != -1) {
                bytes.write(buffer, 0, count);
                if (bytes.size() > 4096) {
                    throw new IOException("Diagnostics session manifest exceeds 4 KiB");
                }
            }
        }
        Properties properties = new Properties();
        properties.load(new ByteArrayInputStream(bytes.toByteArray()));
        return properties;
    }

    private static List<PerfEntry> retainedPerfHistory(File directory) throws IOException {
        File current = currentSessionPerfCsv(directory);
        List<File> files = regularDirectChildren(directory).stream()
                .filter(file -> file.getName().matches("perf-[0-9]+-[0-9]+\\.csv"))
                .sorted(Comparator.comparing(File::getName).reversed())
                .limit(3)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        return files.stream().map(file -> new PerfEntry(file, file.equals(current)))
                .collect(java.util.stream.Collectors.toList());
    }

    private static final class PerfEntry {
        final File file;
        final boolean currentSession;

        PerfEntry(File file, boolean currentSession) {
            this.file = file;
            this.currentSession = currentSession;
        }
    }

    private static String contentsReport(
            List<File> logs, List<String> currentLogNames, List<File> crashReports, File panicReport,
            String startupDiagnostics, List<PerfEntry> perfCsvs, boolean fullHistory) {
        StringBuilder contents = new StringBuilder(
                "Included recognized diagnostic files and bounded best-effort Android logs:\n"
                        + "android-logcat.txt (filtered to this app UID; capture may be unavailable)\n");
        if (hasText(startupDiagnostics)) {
            contents.append("startup-diagnostics.txt (recent app exits and available crash/ANR traces)\n");
        }
        if (!perfCsvs.isEmpty()) {
            for (PerfEntry perfCsv : perfCsvs) {
                String archivePath = perfCsv.currentSession
                        ? "perf/" + perfCsv.file.getName()
                        : "perf/legacy-unknown/" + perfCsv.file.getName();
                appendBoundedFile(contents, archivePath, perfCsv.file, MAX_PERF_CSV_BYTES);
            }
            contents.append("perf working_set_mb and peak_working_set_mb are process RSS on Android, not PSS or GPU memory.\n");
            if (fullHistory) contents.append("CSV files without a matching current-session manifest are labeled legacy/unknown.\n");
        } else {
            contents.append("No performance CSV belongs to the current game session.\n");
        }
        contents.append(fullHistory
                ? "Full retained diagnostic history was explicitly requested.\n"
                : "Only manifest-bound current-session engine logs and performance data are included; older history was omitted.\n");
        if (logs.isEmpty() && crashReports.isEmpty() && panicReport == null) {
            contents.append("No saved engine logs or panic report were present.\n");
        }
        for (File log : logs) {
            String archivePath = log.getName().equals("launcher-preflight-latest.txt")
                    || currentLogNames.contains(log.getName())
                    ? "logs/" + log.getName()
                    : "logs/legacy-unknown/" + log.getName();
            appendBoundedFile(contents, archivePath, log,
                    log.getName().equals("launcher-preflight-latest.txt")
                            ? MAX_PREFLIGHT_BYTES : MAX_ENGINE_LOG_BYTES);
        }
        if (panicReport != null) {
            appendBoundedFile(contents, "crash/except.txt", panicReport, MAX_CRASH_REPORT_BYTES);
        }
        for (File crashReport : crashReports) {
            appendBoundedFile(contents, "crash/" + crashReport.getName(), crashReport,
                    MAX_CRASH_REPORT_BYTES);
        }
        return contents.toString();
    }

    private static void appendBoundedFile(StringBuilder report, String name, File file, long maxBytes) {
        report.append(name).append(" ( ").append(Math.min(file.length(), maxBytes)).append(" of ")
                .append(file.length()).append(" bytes");
        if (file.length() > maxBytes) report.append("; older bytes omitted, tail preserved");
        report.append(" )\n");
    }

    private static boolean hasText(String text) {
        return text != null && !text.trim().isEmpty();
    }

    private static void putText(ZipOutputStream zip, String name, String text, long maxBytes)
            throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > maxBytes) {
            zip.write(bytes, 0, (int) maxBytes);
            zip.write(("\n[Remaining text omitted at the " + maxBytes + " byte safety limit.]\n")
                    .getBytes(StandardCharsets.UTF_8));
        } else {
            zip.write(bytes);
        }
        zip.closeEntry();
    }

    private static void putBoundedFile(ZipOutputStream zip, String name, File file, long maxBytes)
            throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        try (BufferedInputStream input = new BufferedInputStream(new FileInputStream(file))) {
            byte[] buffer = new byte[32 * 1024];
            long omitted = Math.max(0, file.length() - maxBytes);
            if (omitted > 0) {
                zip.write(("[Earlier bytes omitted; final " + maxBytes + " of " + file.length()
                        + " bytes follow.]\n").getBytes(StandardCharsets.UTF_8));
                skipFully(input, omitted);
            }
            long remaining = Math.min(file.length(), maxBytes);
            int count;
            while (remaining > 0 && (count = input.read(buffer, 0, (int) Math.min(buffer.length, remaining))) != -1) {
                zip.write(buffer, 0, count);
                remaining -= count;
            }
        }
        zip.closeEntry();
    }

    private static void skipFully(InputStream input, long bytes) throws IOException {
        long remaining = bytes;
        while (remaining > 0) {
            long skipped = input.skip(remaining);
            if (skipped > 0) {
                remaining -= skipped;
            } else if (input.read() == -1) {
                throw new IOException("Unexpected end of diagnostic file while seeking its tail");
            } else {
                remaining--;
            }
        }
    }

    private static final class SizeLimitedOutputStream extends FilterOutputStream {
        private final long limit;
        private long written;

        SizeLimitedOutputStream(OutputStream output, long limit) {
            super(output);
            this.limit = limit;
        }

        @Override
        public void write(int value) throws IOException {
            requireCapacity(1);
            out.write(value);
            written++;
        }

        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            requireCapacity(length);
            out.write(bytes, offset, length);
            written += length;
        }

        private void requireCapacity(int length) throws IOException {
            if (length < 0 || written + length > limit) {
                throw new IOException("Diagnostic archive exceeds the " + limit + " byte safety limit");
            }
        }
    }

    static final class ExportBundle {
        final File file;
        final int logFileCount;
        final boolean crashReportIncluded;

        ExportBundle(File file, int logFileCount, boolean crashReportIncluded) {
            this.file = file;
            this.logFileCount = logFileCount;
            this.crashReportIncluded = crashReportIncluded;
        }
    }
}
