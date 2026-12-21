package zvezdo4et.cometbrowser;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Window;
import java.awt.Desktop;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.regex.Pattern;

public final class UpdateChecker {
    private static final String APP = "CometBrowser";
    private static final String RELEASES = "https://github.com/Zvezdo444et/" + APP + "/releases";
    private static final Pattern TAG = Pattern.compile(
            "(?i)(?:" + Pattern.quote(APP) + "[-_ ]?)?v?([0-9]{1,9}(?:\\.[0-9]{1,9}){0,3})");

    private UpdateChecker() {}

    record Release(String version, URI page) {}

    static String currentVersion() throws IOException {
        try (var stream = UpdateChecker.class.getResourceAsStream("/app-version.txt")) {
            if (stream == null) throw new IOException("Missing build version");
            String version = new String(stream.readAllBytes(), StandardCharsets.UTF_8).strip();
            if (!TAG.matcher(version).matches()) throw new IOException("Invalid build version");
            return version;
        }
    }

    static boolean newer(String latest, String current) {
        return Arrays.compare(parts(latest), parts(current)) > 0;
    }

    private static int[] parts(String version) {
        return Arrays.copyOf(Arrays.stream(version.split("\\.")).mapToInt(Integer::parseInt).toArray(), 4);
    }

    // GitHub redirects /latest to the stable tag, or to /releases if there are no releases.
    static Release parseRedirect(String location) throws IOException {
        if (RELEASES.equals(location)) return null;
        String prefix = RELEASES + "/tag/";
        if (location == null || !location.startsWith(prefix)) throw new IOException("Unexpected redirect");
        var match = TAG.matcher(location.substring(prefix.length()).replace("%20", " "));
        if (!match.matches()) throw new IOException("Unsupported release tag");
        return new Release(match.group(1), URI.create(location));
    }

    static Release latestRelease() throws IOException {
        var connection = (HttpURLConnection) URI.create(RELEASES + "/latest").toURL().openConnection();
        try {
            connection.setRequestMethod("HEAD");
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setRequestProperty("User-Agent", APP + "-UpdateChecker");
            int status = connection.getResponseCode();
            if (status != 302 && status != 301 && status != 307 && status != 308) {
                throw new IOException("GitHub HTTP " + status);
            }
            return parseRedirect(connection.getHeaderField("Location"));
        } finally {
            connection.disconnect();
        }
    }

    // Accessed only from the UI thread. A manual click can reuse the startup request.
    private static boolean checking;
    private static Window manualOwner;

    public static void check(Window owner, boolean manual) {
        if (manual) manualOwner = owner;
        if (checking) return;
        checking = true;
        Thread.startVirtualThread(() -> {
            try {
                String current = currentVersion();
                Release release = latestRelease();
                boolean available = release != null && newer(release.version(), current);
                String message = "Установлена версия " + current + ".\n"
                        + (available ? "Доступна версия " + release.version() + "."
                        : release == null ? "На GitHub пока нет релизов." : "Обновлений нет.");
                SwingUtilities.invokeLater(() -> finish(owner, message, available ? release.page() : null));
            } catch (IOException | RuntimeException e) {
                SwingUtilities.invokeLater(() -> finish(owner, "Не удалось проверить обновления на GitHub. Повторите позже.", null));
            }
        });
    }

    private static void finish(Window owner, String message, URI page) {
        checking = false;
        if (manualOwner != null) {
            owner = manualOwner;
            manualOwner = null;
        } else if (page == null) {
            return;
        }
        if (!owner.isShowing()) return;
        if (page == null) {
            JOptionPane.showMessageDialog(owner, message, APP, JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Object[] options = {"Открыть на GitHub", "Позже"};
        if (JOptionPane.showOptionDialog(owner, message, APP, JOptionPane.DEFAULT_OPTION,
                JOptionPane.INFORMATION_MESSAGE, null, options, options[0]) == 0) {
            try {
                Desktop.getDesktop().browse(page);
            } catch (IOException | RuntimeException e) {
                JOptionPane.showMessageDialog(owner, "Откройте ссылку в браузере:\n" + page,
                        APP, JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
