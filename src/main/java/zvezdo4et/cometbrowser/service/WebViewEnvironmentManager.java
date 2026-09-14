package zvezdo4et.cometbrowser.service;

import com.sun.jna.Pointer;
import com.sun.jna.WString;
import zvezdo4et.cometbrowser.model.BrowserProfile;
import zvezdo4et.cometbrowser.native_.CometWebView2Library;
import zvezdo4et.cometbrowser.native_.WebView2Thread;

import javax.swing.*;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Logger;

public class WebViewEnvironmentManager {

    private static final Logger LOG = Logger.getLogger(WebViewEnvironmentManager.class.getName());
    private static WebViewEnvironmentManager instance;

    private final CometWebView2Library lib = CometWebView2Library.INSTANCE;
    private final Map<String, Pointer> environments = new ConcurrentHashMap<>();
    private final Map<String, List<Consumer<Pointer>>> waiters = new ConcurrentHashMap<>();
    private final Set<String> creating = ConcurrentHashMap.newKeySet();
    private final Map<String, CometWebView2Library.EnvironmentReadyCallback> callbackRefs = new ConcurrentHashMap<>();

    private volatile boolean shuttingDown = false;

    private WebViewEnvironmentManager() {
    }

    public static synchronized WebViewEnvironmentManager getInstance() {
        if (instance == null) instance = new WebViewEnvironmentManager();
        return instance;
    }

    public void getOrCreateEnvironmentAsync(BrowserProfile profile, Consumer<Pointer> onReady) {
        String profileId = profile.getId();

        Pointer existing = environments.get(profileId);
        if (existing != null) {
            onReady.accept(existing);
            return;
        }

        waiters.computeIfAbsent(profileId, k -> new CopyOnWriteArrayList<>()).add(onReady);

        if (!creating.add(profileId)) {
            return;
        }

        String userDataFolder = profile.getDataDir() + File.separator + "webview2";
        new File(userDataFolder).mkdirs();
        WString udf = new WString(userDataFolder);

        CometWebView2Library.EnvironmentReadyCallback callback = (wrapperPtr, success, userData) ->
                SwingUtilities.invokeLater(() -> {
                    creating.remove(profileId);
                    callbackRefs.remove(profileId);

                    if (shuttingDown) {
                        if (success && wrapperPtr != null) {
                            WebView2Thread.getInstance().submitAsync(() -> lib.CometWV2_DestroyEnvironment(wrapperPtr));
                        }
                        List<Consumer<Pointer>> abandoned = waiters.remove(profileId);
                        if (abandoned != null) {
                            for (Consumer<Pointer> w : abandoned) w.accept(null);
                        }
                        return;
                    }

                    if (success && wrapperPtr != null) {
                        environments.put(profileId, wrapperPtr);
                        LOG.info("[WebViewEnvironmentManager] Environment ready for profile=" + profileId);
                    } else {
                        LOG.warning("[WebViewEnvironmentManager] Failed to create environment for profile=" + profileId);
                    }
                    List<Consumer<Pointer>> pending = waiters.remove(profileId);
                    if (pending != null) {
                        for (Consumer<Pointer> w : pending) {
                            w.accept(success ? wrapperPtr : null);
                        }
                    }
                });

        callbackRefs.put(profileId, callback);

        WebView2Thread.getInstance().submitAsync(() ->
                lib.CometWV2_CreateEnvironmentAsync(udf, callback, Pointer.NULL));

        LOG.info("[WebViewEnvironmentManager] Creating environment (async) for profile=" + profileId);
    }

    public void destroyEnvironment(String profileId) {
        Pointer env = environments.remove(profileId);
        creating.remove(profileId);
        callbackRefs.remove(profileId);
        waiters.remove(profileId);
        if (env != null) {
            LOG.info("[WebViewEnvironmentManager] Destroying shared environment for profile=" + profileId);
            WebView2Thread.getInstance().submitAsync(() -> lib.CometWV2_DestroyEnvironment(env));
        }
    }

    public void destroyAll() {
        shuttingDown = true;
        for (Map.Entry<String, Pointer> entry : environments.entrySet()) {
            Pointer env = entry.getValue();
            if (env == null) continue;
            LOG.info("[WebViewEnvironmentManager] Destroying shared environment for profile=" + entry.getKey());
            WebView2Thread.getInstance().submitAsync(() -> lib.CometWV2_DestroyEnvironment(env));
        }
        environments.clear();
        creating.clear();
        callbackRefs.clear();
        waiters.clear();
    }
}