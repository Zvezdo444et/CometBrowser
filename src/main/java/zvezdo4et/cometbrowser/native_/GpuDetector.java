package zvezdo4et.cometbrowser.native_;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

public final class GpuDetector {

    private static final Logger LOG = Logger.getLogger(GpuDetector.class.getName());

    private static final String[] DEDICATED_MARKERS = {
            "nvidia", "geforce", "rtx", "gtx", "quadro",
            "radeon", "amd radeon", "firepro", "radeon pro"
    };

    private static volatile Boolean cachedResult;

    private GpuDetector() {
    }

    public static boolean hasDedicatedGpu() {
        Boolean cached = cachedResult;
        if (cached != null) return cached;
        synchronized (GpuDetector.class) {
            if (cachedResult != null) return cachedResult;
            boolean result = detect();
            cachedResult = result;
            return result;
        }
    }

    private static boolean detect() {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "powershell", "-NoProfile", "-NonInteractive", "-Command",
                    "Get-CimInstance Win32_VideoController | Select-Object -ExpandProperty Name");
            pb.redirectErrorStream(true);
            Process process = pb.start();

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append('\n');
                }
            }

            boolean finished = process.waitFor(5, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                LOG.warning("[GpuDetector] Detection timed out, assuming integrated GPU only");
                return false;
            }

            String normalized = output.toString().toLowerCase(Locale.ROOT);
            for (String marker : DEDICATED_MARKERS) {
                if (normalized.contains(marker)) {
                    LOG.info("[GpuDetector] Dedicated GPU detected via marker: " + marker);
                    return true;
                }
            }
            LOG.info("[GpuDetector] No dedicated GPU markers found: " + normalized.trim());
            return false;
        } catch (Exception e) {
            LOG.warning("[GpuDetector] Detection failed, assuming integrated GPU only: " + e.getMessage());
            return false;
        }
    }
}