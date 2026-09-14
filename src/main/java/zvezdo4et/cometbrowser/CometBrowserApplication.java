package zvezdo4et.cometbrowser;

import zvezdo4et.cometbrowser.controller.MainWindow;
import zvezdo4et.cometbrowser.native_.WebView2GpuConfig;
import zvezdo4et.cometbrowser.service.*;

import javax.swing.*;
import java.util.logging.Logger;

public class CometBrowserApplication {

    private static final Logger LOG = Logger.getLogger(CometBrowserApplication.class.getName());

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        System.setProperty("sun.java2d.uiScale.enabled", "true");

        try {
            SettingsManager.getInstance().initialize();
            ProfileManager.getInstance().initialize();
            SessionPersistenceService.getInstance().initialize();
            BookmarkManager.getInstance().initialize();
            WebView2GpuConfig.apply(SettingsManager.getInstance().isHardwareAccelerationEnabled());
        } catch (Exception e) {
            LOG.severe("Failed to initialize: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() ->
                WebViewEnvironmentManager.getInstance().destroyAll()));

        SwingUtilities.invokeLater(() -> {
            MainWindow window = new MainWindow();
            window.setVisible(true);
        });
    }
}