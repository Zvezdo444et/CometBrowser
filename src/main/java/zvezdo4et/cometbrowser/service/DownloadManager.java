package zvezdo4et.cometbrowser.service;

import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.logging.Logger;

public class DownloadManager {

    private static final Logger LOG = Logger.getLogger(DownloadManager.class.getName());
    private static DownloadManager instance;

    private final ExecutorService executor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "Download-Worker");
        t.setDaemon(true);
        return t;
    });

    private final List<DownloadEntry> downloads = Collections.synchronizedList(new ArrayList<>());
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<DownloadEntry>> startListeners = new CopyOnWriteArrayList<>();

    public static class DownloadEntry {
        public final String url;
        public final String filename;
        public final long startedAt;
        public volatile long bytesReceived;
        public volatile long totalBytes = -1;
        public volatile boolean done;
        public volatile boolean failed;
        public volatile String error;
        public volatile String destPath;
        public volatile double speedBps;          // сглаженная скорость, байт/с
        volatile long lastNotifyAt;
        volatile long lastSampleAt;
        volatile long lastSampleBytes;

        DownloadEntry(String url, String filename) {
            this.url = url;
            this.filename = filename;
            this.startedAt = System.currentTimeMillis();
        }

        public int getPercent() {
            if (totalBytes <= 0) return -1;
            return (int) Math.min(100, (bytesReceived * 100) / totalBytes);
        }

        public String eta() {
            if (done || failed || totalBytes <= 0 || speedBps < 1) return "";
            long sec = (long) ((totalBytes - bytesReceived) / speedBps);
            if (sec < 0) sec = 0;
            return sec >= 60 ? (sec / 60) + " мин " + (sec % 60) + " с" : sec + " с";
        }
    }

    private DownloadManager() {
    }

    public static DownloadManager getInstance() {
        if (instance == null) instance = new DownloadManager();
        return instance;
    }

    public void addListener(Runnable r) {
        listeners.add(r);
    }

    public void removeListener(Runnable r) {
        listeners.remove(r);
    }

    public void addStartListener(Consumer<DownloadEntry> l) {
        startListeners.add(l);
    }

    public void removeStartListener(Consumer<DownloadEntry> l) {
        startListeners.remove(l);
    }

    private void notifyListeners() {
        for (Runnable r : listeners) {
            try {
                r.run();
            } catch (Exception ignored) {
            }
        }
    }

    private void notifyStartListeners(DownloadEntry entry) {
        for (Consumer<DownloadEntry> l : startListeners) {
            try {
                l.accept(entry);
            } catch (Exception ignored) {
            }
        }
    }

    public DownloadEntry startNativeDownload(String url, String filePath, long totalBytes) {
        String filename = new File(filePath).getName();
        if (filename.isBlank()) filename = extractFilename(url);
        DownloadEntry entry = new DownloadEntry(url, filename);
        entry.destPath = filePath;
        entry.totalBytes = totalBytes;
        downloads.add(0, entry);
        LOG.info("[DownloadManager] Native download started: " + url + " -> " + filePath);
        notifyStartListeners(entry);
        notifyListeners();
        return entry;
    }

    public void updateProgress(String filePath, long bytesReceived, long totalBytes) {
        DownloadEntry e = findByPath(filePath);
        if (e == null) return;
        long now = System.currentTimeMillis();
        e.bytesReceived = bytesReceived;
        if (totalBytes > 0) e.totalBytes = totalBytes;

        if (e.lastSampleAt == 0) { e.lastSampleAt = now; e.lastSampleBytes = bytesReceived; }
        long dt = now - e.lastSampleAt;
        if (dt >= 500) {                                           // скорость считаем раз в 0.5 с
            double inst = (bytesReceived - e.lastSampleBytes) * 1000.0 / dt;
            if (inst < 0) inst = 0;
            e.speedBps = e.speedBps == 0 ? inst : e.speedBps * 0.7 + inst * 0.3;   // сглаживание
            e.lastSampleAt = now;
            e.lastSampleBytes = bytesReceived;
        }
        if (now - e.lastNotifyAt < 150) return;                    // не чаще ~6 раз в секунду
        e.lastNotifyAt = now;
        notifyListeners();
    }

    /** -2 нет активных, -1 размер неизвестен, 0..100 общий процент. */
    public int getActiveProgress() {
        long got = 0, total = 0; boolean any = false, unknown = false;
        synchronized (downloads) {
            for (DownloadEntry e : downloads) {
                if (e.done || e.failed) continue;
                any = true;
                if (e.totalBytes <= 0) unknown = true;
                else { got += e.bytesReceived; total += e.totalBytes; }
            }
        }
        if (!any) return -2;
        if (unknown || total <= 0) return -1;
        return (int) Math.min(100, got * 100 / total);
    }

    public void updateState(String filePath, int state) {
        DownloadEntry e = findByPath(filePath);
        if (e == null) return;
        if (state == 2) {
            e.done = true;
            if (e.totalBytes > 0) e.bytesReceived = e.totalBytes;
            LOG.info("[DownloadManager] Native download completed: " + filePath);
        } else if (state == 1) {
            e.failed = true;
            e.error = "Прервано";
            LOG.warning("[DownloadManager] Native download interrupted: " + filePath);
        }
        notifyListeners();
    }

    private DownloadEntry findByPath(String filePath) {
        synchronized (downloads) {
            for (DownloadEntry e : downloads) {
                if (filePath.equals(e.destPath)) return e;
            }
        }
        return null;
    }

    public List<DownloadEntry> getDownloads() {
        return Collections.unmodifiableList(new ArrayList<>(downloads));
    }

    public void openDownloadsFolder() {
        try {
            Desktop.getDesktop().open(
                    new File(SettingsManager.getInstance().getDownloadsFolder()));
        } catch (Exception e) {
            LOG.warning("[DownloadManager] Cannot open downloads folder: " + e.getMessage());
        }
    }

    /** Reveal this download, even if the default download folder has since changed. */
    public boolean revealFile(DownloadEntry entry) {
        if (!entry.done || entry.failed || entry.destPath == null || entry.destPath.isBlank()) return false;
        try {
            File file = new File(entry.destPath).getAbsoluteFile();
            File parent = file.getParentFile();
            if (parent == null || !parent.isDirectory()) return false;
            Desktop desktop = Desktop.getDesktop();
            if (file.isFile()) {
                if (desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR)) {
                    desktop.browseFileDirectory(file);
                    return true;
                }
                if (System.getProperty("os.name").startsWith("Windows")) {
                    File explorer = new File(System.getenv("SystemRoot"), "explorer.exe");
                    new ProcessBuilder(explorer.getPath(), "/select,", file.getPath()).start();
                    return true;
                }
            }
            desktop.open(parent);
            return true;
        } catch (Exception ex) {
            LOG.warning("[DownloadManager] Cannot reveal download: " + ex.getMessage());
            return false;
        }
    }

    public void openFile(DownloadEntry entry) {
        if (entry.destPath == null) return;
        try {
            Desktop.getDesktop().open(new File(entry.destPath));
            LOG.info("[DownloadManager] Opened file: " + entry.destPath);
        } catch (Exception e) {
            LOG.warning("[DownloadManager] Cannot open file: " + e.getMessage());
        }
    }

    public void openFileWith(DownloadEntry entry) {
        if (entry.destPath == null) return;
        try {
            new ProcessBuilder("rundll32.exe", "shell32.dll,OpenAs_RunDLL", entry.destPath).start();
            LOG.info("[DownloadManager] Opened 'Open With' dialog for: " + entry.destPath);
        } catch (Exception e) {
            LOG.warning("[DownloadManager] Cannot open 'Open With' dialog: " + e.getMessage());
        }
    }

    private String extractFilename(String url) {
        String path = url.split("[?#]")[0];
        int slash = path.lastIndexOf('/');
        String name = slash >= 0 ? path.substring(slash + 1) : path;
        if (name.isBlank()) name = "download";
        try {
            name = java.net.URLDecoder.decode(name, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
        return name;
    }
}