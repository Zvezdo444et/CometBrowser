package zvezdo4et.cometbrowser.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.*;

public final class AppLogger {

    private static final Logger ROOT = Logger.getLogger("");
    private static final Logger APP_ROOT = Logger.getLogger("zvezdo4et.cometbrowser");
    private static final String[] NOISY_PACKAGES = {
            "java.awt", "sun.awt", "javax.swing", "sun.java2d"
    };

    private static FileHandler fileHandler;
    private static FileHandler criticalHandler;
    private static Path currentLogFile;
    private static Path currentCriticalLogFile;

    private AppLogger() {
    }

    public static void initialize() {
        String appData = UserDataDirUtil.getAppDataDir();
        Path logsDir = Path.of(appData, "logs");
        try {
            Files.createDirectories(logsDir);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }

        rotateOldLogs(logsDir, null);
        cleanupEmptyCriticalLogs(logsDir);

        String timestamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        currentLogFile = logsDir.resolve("session_" + timestamp + ".log");
        currentCriticalLogFile = logsDir.resolve("critical_" + timestamp + ".log");

        SimpleFormatter formatter = new SimpleFormatter() {
            private final DateTimeFormatter dtf =
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

            @Override
            public String format(LogRecord r) {
                String ts = LocalDateTime.now().format(dtf);
                String level = r.getLevel().getName();
                String logger = r.getLoggerName();
                if (logger != null && logger.contains(".")) {
                    logger = logger.substring(logger.lastIndexOf('.') + 1);
                }
                String msg = formatMessage(r);
                StringBuilder sb = new StringBuilder();
                sb.append(ts).append(" [").append(level).append("] ")
                        .append(logger).append(": ").append(msg).append("\n");
                if (r.getThrown() != null) {
                    StringWriter sw = new StringWriter();
                    r.getThrown().printStackTrace(new PrintWriter(sw));
                    sb.append(sw);
                }
                return sb.toString();
            }
        };

        try {
            fileHandler = new FileHandler(currentLogFile.toString(), false);
            fileHandler.setFormatter(formatter);
            fileHandler.setLevel(Level.FINE);
            ROOT.addHandler(fileHandler);
        } catch (IOException e) {
            e.printStackTrace();
        }

        try {
            criticalHandler = new FileHandler(currentCriticalLogFile.toString(), true);
            criticalHandler.setFormatter(formatter);
            criticalHandler.setLevel(Level.SEVERE);
            ROOT.addHandler(criticalHandler);
        } catch (IOException e) {
            e.printStackTrace();
        }

        ROOT.setLevel(Level.INFO);
        APP_ROOT.setLevel(Level.FINE);

        for (String pkg : NOISY_PACKAGES) {
            Logger noisy = Logger.getLogger(pkg);
            noisy.setLevel(Level.WARNING);
            noisy.setUseParentHandlers(true);
        }

        for (Handler h : ROOT.getHandlers()) {
            if (h instanceof ConsoleHandler) {
                ROOT.removeHandler(h);
            }
        }
        ConsoleHandler ch = new ConsoleHandler();
        ch.setLevel(Level.INFO);
        ch.setFormatter(formatter);
        ROOT.addHandler(ch);

        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) ->
                Logger.getLogger("UncaughtException").log(Level.SEVERE,
                        "Необработанное исключение в потоке " + thread.getName(), throwable));

        ROOT.info("[AppLogger] Log file: " + currentLogFile);
        ROOT.info("[AppLogger] Critical log file: " + currentCriticalLogFile);
        ROOT.info("[AppLogger] App data dir: " + appData);
        ROOT.info("[AppLogger] Java version: " + System.getProperty("java.version"));
        ROOT.info("[AppLogger] OS: " + System.getProperty("os.name") + " " + System.getProperty("os.version"));
    }

    public static void shutdown() {
        ROOT.info("[AppLogger] Shutting down, rotating logs");
        if (fileHandler != null) {
            fileHandler.flush();
            fileHandler.close();
            ROOT.removeHandler(fileHandler);
        }
        if (criticalHandler != null) {
            criticalHandler.flush();
            criticalHandler.close();
            ROOT.removeHandler(criticalHandler);
        }
        String appData = UserDataDirUtil.getAppDataDir();
        Path logsDir = Path.of(appData, "logs");
        rotateOldLogs(logsDir, currentCriticalLogFile);
        deleteIfEmpty(currentCriticalLogFile);
    }

    private static void deleteIfEmpty(Path file) {
        if (file == null) return;
        try {
            if (Files.exists(file) && Files.size(file) == 0) {
                Files.delete(file);
            }
        } catch (IOException ignored) {
        }
    }

    private static void cleanupEmptyCriticalLogs(Path logsDir) {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(logsDir, "critical_*.log")) {
            for (Path p : stream) {
                try {
                    if (Files.size(p) == 0) Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            }
        } catch (IOException ignored) {
        }
    }

    private static void rotateOldLogs(Path logsDir, Path skip) {
        if (logsDir == null || !Files.isDirectory(logsDir)) {
            return;
        }
        try (DirectoryStream<Path> stream =
                     Files.newDirectoryStream(logsDir, "session_*.log")) {
            for (Path old : stream) {
                if (skip != null && old.equals(skip)) continue;
                boolean hasCritical = fileContainsSevere(old);
                if (hasCritical) {
                    String name = old.getFileName().toString()
                            .replace("session_", "critical_");
                    Path dest = logsDir.resolve(name);
                    try {
                        Files.move(old, dest, StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                } else {
                    try {
                        Files.deleteIfExists(old);
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static boolean fileContainsSevere(Path file) {
        try (BufferedReader br = Files.newBufferedReader(file)) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.contains("[SEVERE]")) return true;
            }
        } catch (IOException e) {
        }
        return false;
    }
}