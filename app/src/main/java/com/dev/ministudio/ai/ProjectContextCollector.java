package com.dev.ministudio.ai;

import android.os.Environment;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Builds a small, bounded source snapshot for AI requests.
 * Only text source/config files are included; secrets, build output and VCS data are excluded.
 */
public final class ProjectContextCollector {
    private static final int MAX_FILES = 10;
    private static final int MAX_FILE_CHARS = 3200;
    private static final int MAX_TOTAL_CHARS = 18000;

    private ProjectContextCollector() {}

    public static String collect(String projectName, String currentlyOpenPath) {
        if (projectName == null || projectName.trim().isEmpty()) return "";
        try {
            File projectsRoot = new File(Environment.getExternalStorageDirectory(),
                    "MiniStudio").getCanonicalFile();
            File base = new File(projectsRoot, projectName.trim()).getCanonicalFile();
            if (!base.getPath().startsWith(projectsRoot.getPath() + File.separator)
                    || !base.isDirectory()) return "";
            List<File> files = new ArrayList<>();
            collectFiles(base, base, files, 0);
            Collections.sort(files, Comparator.comparingInt(ProjectContextCollector::priority)
                    .thenComparing(File::getPath));

            StringBuilder out = new StringBuilder();
            int count = 0;
            for (File file : files) {
                if (count >= MAX_FILES || out.length() >= MAX_TOTAL_CHARS) break;
                String relative = base.toURI().relativize(file.toURI()).getPath();
                if (currentlyOpenPath != null && !currentlyOpenPath.isEmpty()
                        && (currentlyOpenPath.endsWith(relative) || relative.endsWith(currentlyOpenPath))) {
                    continue;
                }
                String content = readBounded(file, MAX_FILE_CHARS);
                if (content.trim().isEmpty()) continue;
                int remaining = MAX_TOTAL_CHARS - out.length();
                if (content.length() > remaining) content = content.substring(0, remaining);
                out.append("\n--- FILE: ").append(relative).append(" ---\n")
                        .append(content).append("\n");
                count++;
            }
            if (out.length() == 0) return "";
            return "\nProject source snapshot (selected files; may be partial):\n" + out;
        } catch (Exception ignored) {
            return "";
        }
    }

    private static void collectFiles(File base, File dir, List<File> result, int depth) throws Exception {
        if (depth > 12 || result.size() > 120) return;
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File child : children) {
            String name = child.getName().toLowerCase(Locale.ROOT);
            if (child.isDirectory()) {
                if (name.equals(".git") || name.equals(".gradle") || name.equals("build")
                        || name.equals("node_modules") || name.equals(".idea")
                        || name.equals("captures") || name.equals("outputs")) continue;
                collectFiles(base, child, result, depth + 1);
            } else if (child.isFile() && isAllowed(child.getName()) && !isSensitiveName(name)) {
                String canonical = child.getCanonicalPath();
                if (canonical.startsWith(base.getCanonicalPath() + File.separator)) result.add(child);
            }
        }
    }

    private static boolean isAllowed(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.equals("strings.xml")) return false;
        return n.endsWith(".java") || n.endsWith(".kt") || n.endsWith(".xml")
                || n.equals("build.gradle") || n.equals("build.gradle.kts")
                || n.equals("settings.gradle") || n.equals("settings.gradle.kts")
                || n.endsWith(".md");
    }

    private static boolean isSensitiveName(String name) {
        return name.equals("local.properties") || name.equals("gradle.properties")
                || name.equals("google-services.json") || name.contains("secret")
                || name.contains("credential") || name.contains("keystore")
                || name.endsWith(".jks") || name.endsWith(".keystore")
                || name.equals(".env") || name.startsWith(".env.");
    }

    private static int priority(File file) {
        String n = file.getName().toLowerCase(Locale.ROOT);
        if (n.equals("androidmanifest.xml")) return 0;
        if (n.equals("build.gradle") || n.equals("build.gradle.kts")) return 1;
        if (n.equals("settings.gradle") || n.equals("settings.gradle.kts")) return 2;
        if (n.equals("mainactivity.java") || n.equals("mainactivity.kt")) return 3;
        if (n.endsWith(".java") || n.endsWith(".kt")) return 4;
        if (n.endsWith(".xml")) return 5;
        return 6;
    }

    private static String readBounded(File file, int limit) {
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            char[] buffer = new char[1024];
            int read;
            while ((read = reader.read(buffer)) != -1 && result.length() < limit) {
                int accepted = Math.min(read, limit - result.length());
                result.append(buffer, 0, accepted);
            }
        } catch (Exception ignored) {
            return "";
        }
        String text = result.toString();
        // Redact common credential assignments and provider token formats before sending context.
        text = text.replaceAll("(?i)(api[_-]?key|access[_-]?token|refresh[_-]?token|password|client[_-]?secret|authorization)\\s*[:=]\\s*[^\\s,;]+", "$1=<REDACTED>");
        text = text.replaceAll("gsk_[A-Za-z0-9]{16,}", "<REDACTED_GROQ_KEY>");
        text = text.replaceAll("(?i)AKIA[0-9A-Z]{16}", "<REDACTED_AWS_KEY>");
        return text;
    }
}
