package zvezdo4et.cometbrowser;

import zvezdo4et.cometbrowser.controller.MainWindow;
import zvezdo4et.cometbrowser.model.TabSession;
import zvezdo4et.cometbrowser.native_.WebView2GpuConfig;
import zvezdo4et.cometbrowser.service.*;
import zvezdo4et.cometbrowser.util.AppLogger;
import zvezdo4et.cometbrowser.util.Theme;

import javax.swing.*;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CometBrowserApplication {

    private static final Logger LOG = Logger.getLogger(CometBrowserApplication.class.getName());

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        System.setProperty("sun.java2d.uiScale.enabled", "true");
        // §4.2: noerasebackground отключает стирание фона AWT перед отрисовкой — убирает вспышки при ресайзе
        System.setProperty("sun.awt.noerasebackground", "true");
        System.setProperty("sun.java2d.d3d", "true");

        AppLogger.initialize();

        String startupTarget = extractStartupTarget(args);

        try {
            SettingsManager.getInstance().initialize();
            ProfileManager.getInstance().initialize();
            SessionPersistenceService.getInstance().initialize();
            BookmarkManager.getInstance().initialize();
            WebView2GpuConfig.apply(SettingsManager.getInstance().isHardwareAccelerationEnabled());
            // Автоочистка «профилей-сирот» отключена: при непрочитанном/битом
            // sessions.json она удаляла с диска папку живой орбиты вместе с куками.
            // Удаление орбиты пользователем и так идёт через ProfileManager.deleteProfile.
            // pruneOrphanedProfiles();
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Failed to initialize", e);
            System.exit(1);
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() ->
                WebViewEnvironmentManager.getInstance().destroyAll()));

        SwingUtilities.invokeLater(() -> {
            Theme.apply(Theme.Palette.fromId(SettingsManager.getInstance().getThemeId()));
            MainWindow window = new MainWindow(startupTarget);
            window.setVisible(true);
            UpdateChecker.check(window, false);
        });
    }

    private static String extractStartupTarget(String[] args) {
        if (args == null) return null;
        for (String arg : args) {
            if (arg == null || arg.isBlank()) continue;
            if (arg.startsWith("--")) continue;
            return arg;
        }
        return null;
    }

    private static void pruneOrphanedProfiles() {
        Set<String> referenced = new HashSet<>();
        for (TabSession s : SessionPersistenceService.getInstance().getAllSessions()) {
            referenced.add(s.getProfileId());
        }
        String lastProfile = SettingsManager.getInstance().getLastProfileId();
        if (lastProfile != null) referenced.add(lastProfile);
        ProfileManager.getInstance().pruneOrphanedProfiles(referenced);
    }
}