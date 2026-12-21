package zvezdo4et.cometbrowser.controller;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.RECT;
import zvezdo4et.cometbrowser.native_.CometWebView2Library;
import zvezdo4et.cometbrowser.native_.WebView2Thread;
import zvezdo4et.cometbrowser.util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyBoundsAdapter;
import java.awt.event.HierarchyEvent;
import java.util.function.Consumer;
import java.util.logging.Logger;

public class WebView2Panel extends Canvas {

    public interface DownloadListener {
        void onStarted(String url, String filePath, long totalBytes);

        void onProgress(String filePath, long bytesReceived, long totalBytes);

        void onStateChanged(String filePath, int state);
    }

    private static final Logger LOG = Logger.getLogger(WebView2Panel.class.getName());

    private final CometWebView2Library lib = CometWebView2Library.INSTANCE;

    private volatile Pointer handle;

    private boolean createDispatched = false;

    private int lastResizeW = -1;
    private int lastResizeH = -1;
    private boolean resizePending = false;

    private final String userDataFolder;
    private String initialUrl;
    private final Pointer sharedEnv;
    private String downloadsFolder;

    private volatile boolean backgroundState = false;
    private volatile boolean shown = false;            // выбрана ли карточка "web" в этой вкладке
    private volatile boolean lastNativeVisible = false; // что мы реально отправили в нативку

    private Consumer<String> onTitleChanged;
    private Consumer<String> onUrlChanged;
    private Consumer<Boolean> onLoadingChanged;
    private Consumer<String> onNewWindowRequested;
    private DownloadListener downloadListener;

    private CometWebView2Library.TitleChangedCallback titleCb;
    private CometWebView2Library.UrlChangedCallback urlCb;
    private CometWebView2Library.LoadingChangedCallback loadingCb;
    private CometWebView2Library.DownloadStartedCallback downloadStartedCb;
    private CometWebView2Library.DownloadProgressCallback downloadProgressCb;
    private CometWebView2Library.DownloadStateChangedCallback downloadStateCb;
    private CometWebView2Library.NewWindowRequestedCallback newWindowCb;

    private final Timer resizeDebounce;

    public WebView2Panel(String userDataFolder, String initialUrl, Pointer sharedEnv) {
        this.userDataFolder = userDataFolder;
        this.initialUrl = initialUrl;
        this.sharedEnv = sharedEnv;
        setBackground(Theme.colors().VOID);                      // было Color.BLACK -> чёрная вспышка
        setMinimumSize(new Dimension(1, 1));

        resizeDebounce = new Timer(80, e -> doResizeFromEdt());
        resizeDebounce.setRepeats(false);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                resizeDebounce.restart();
            }
        });

        addHierarchyBoundsListener(new HierarchyBoundsAdapter() {
            @Override
            public void ancestorResized(HierarchyEvent e) {
                resizeDebounce.restart();
            }
        });

        LOG.fine("[WebView2Panel] Created for userDataFolder=" + userDataFolder + " initialUrl=" + initialUrl
                + " sharedEnv=" + sharedEnv);
    }

    public void setOnTitleChanged(Consumer<String> cb) {
        this.onTitleChanged = cb;
    }

    public void setOnUrlChanged(Consumer<String> cb) {
        this.onUrlChanged = cb;
    }

    public void setOnLoadingChanged(Consumer<Boolean> cb) {
        this.onLoadingChanged = cb;
    }

    public void setOnNewWindowRequested(Consumer<String> cb) {
        this.onNewWindowRequested = cb;
    }

    public void setDownloadsFolder(String folder) {
        this.downloadsFolder = folder;
    }

    public void setDownloadListener(DownloadListener l) {
        this.downloadListener = l;
    }

    /** Canvas не должен стирать фон сам: это и есть мерцание. */
    @Override
    public void update(Graphics g) {
        paint(g);
    }

    @Override
    public void paint(Graphics g) {
        g.setColor(Theme.colors().VOID);
        g.fillRect(0, 0, getWidth(), getHeight());
    }

    public void setShown(boolean s) {
        this.shown = s;
        syncNativeVisibility();
        if (s) forceResize();
    }

    public void setBackgroundState(boolean inBackground) {
        this.backgroundState = inBackground;
        syncNativeVisibility();
        if (!inBackground) forceResize();
    }

    public boolean isBackgroundState() {
        return backgroundState;
    }

    /** ЕДИНСТВЕННОЕ место, где вызывается CometWV2_SetVisible. */
    private void syncNativeVisibility() {
        Pointer h = handle;
        if (h == null) return;
        boolean v = shown && !backgroundState;
        if (v == lastNativeVisible) return;              // ничего не изменилось — ничего не шлём
        lastNativeVisible = v;
        WebView2Thread.getInstance().submitAsync(() -> lib.CometWV2_SetVisible(h, v));
    }

    @Override
    public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(this::onAttached);
    }

    @Override
    public void removeNotify() {
        resizeDebounce.stop();
        resizePending = false;
        super.removeNotify();
    }

    private void onAttached() {
        if (createDispatched) {
            Pointer h = handle;
            if (h != null) {
                lastResizeW = -1;
                lastResizeH = -1;
                syncNativeVisibility();
                SwingUtilities.invokeLater(() -> {
                    Timer t = new Timer(100, ev -> doResizeFromEdt());
                    t.setRepeats(false);
                    t.start();
                });
            } else {
                Timer t = new Timer(100, ev -> onAttached());
                t.setRepeats(false);
                t.start();
            }
            return;
        }

        long hwndLong = Native.getComponentID(this);
        if (hwndLong == 0) {
            Timer t = new Timer(50, ev -> onAttached());
            t.setRepeats(false);
            t.start();
            return;
        }

        createDispatched = true;
        HWND hwnd = new HWND(Pointer.createConstant(hwndLong));

        titleCb = (title, userData) -> {
            String s = title == null ? "" : title.toString();
            if (onTitleChanged != null) SwingUtilities.invokeLater(() -> onTitleChanged.accept(s));
        };

        urlCb = (url, userData) -> {
            String s = url == null ? "" : url.toString();
            LOG.fine("[WebView2Panel] url changed: " + s);
            if (onUrlChanged != null) SwingUtilities.invokeLater(() -> onUrlChanged.accept(s));
        };

        loadingCb = (isLoading, userData) -> {
            if (onLoadingChanged != null) SwingUtilities.invokeLater(() -> onLoadingChanged.accept(isLoading));
        };

        newWindowCb = (url, userData) -> {
            String s = url == null ? "" : url.toString();
            LOG.info("[WebView2Panel] New window requested: " + s);
            if (onNewWindowRequested != null && !s.isBlank()) {
                SwingUtilities.invokeLater(() -> onNewWindowRequested.accept(s));
            }
        };

        downloadStartedCb = (url, filePath, totalBytes, userData) -> {
            String u = url == null ? "" : url.toString();
            String fp = filePath == null ? "" : filePath.toString();
            LOG.info("[WebView2Panel] Download started: " + u + " -> " + fp);
            if (downloadListener != null)
                SwingUtilities.invokeLater(() -> downloadListener.onStarted(u, fp, totalBytes));
        };

        downloadProgressCb = (filePath, bytesReceived, totalBytes, userData) -> {
            String fp = filePath == null ? "" : filePath.toString();
            if (downloadListener != null)
                SwingUtilities.invokeLater(() -> downloadListener.onProgress(fp, bytesReceived, totalBytes));
        };

        downloadStateCb = (filePath, state, userData) -> {
            String fp = filePath == null ? "" : filePath.toString();
            LOG.info("[WebView2Panel] Download state changed: " + fp + " state=" + state);
            if (downloadListener != null)
                SwingUtilities.invokeLater(() -> downloadListener.onStateChanged(fp, state));
        };

        WString udf = new WString(userDataFolder);
        WString url = initialUrl != null ? new WString(initialUrl) : null;
        final long capturedHwnd = hwndLong;

        WebView2Thread.getInstance().submitAsync(() -> {
            Pointer h = lib.CometWV2_Create(
                    hwnd, sharedEnv, udf, url, titleCb, urlCb, loadingCb, Pointer.NULL);
            handle = h;
            if (h == null) {
                LOG.severe("[WebView2Panel] CometWV2_Create returned NULL for " + userDataFolder);
                return;
            }
            LOG.info("[WebView2Panel] CometWV2_Create OK handle=" + h
                    + " hwnd=0x" + Long.toHexString(capturedHwnd) + " sharedEnv=" + sharedEnv);

            try {
                if (downloadsFolder != null) {
                    lib.CometWV2_SetDownloadFolder(h, new WString(downloadsFolder));
                }
                lib.CometWV2_SetDownloadCallback(h, downloadStartedCb, downloadProgressCb, downloadStateCb, Pointer.NULL);
            } catch (UnsatisfiedLinkError ex) {
                LOG.warning("[WebView2Panel] Native library does not support download callbacks: " + ex.getMessage());
            }

            try {
                lib.CometWV2_SetNewWindowCallback(h, newWindowCb, Pointer.NULL);
            } catch (UnsatisfiedLinkError ex) {
                LOG.warning("[WebView2Panel] Native library does not support new window callback: " + ex.getMessage());
            }

            RECT rc = new RECT();
            if (User32.INSTANCE.GetClientRect(new HWND(Pointer.createConstant(capturedHwnd)), rc)) {
                int w = rc.right - rc.left;
                int ht = rc.bottom - rc.top;
                if (w > 0 && ht > 0) {
                    lib.CometWV2_Resize(h, 0, 0, w, ht);
                    boolean v = shown && !backgroundState;
                    lastNativeVisible = v;
                    lib.CometWV2_SetVisible(h, v);
                    SwingUtilities.invokeLater(this::forceResize);
                    return;
                }
            }
            SwingUtilities.invokeLater(() -> {
                Timer t = new Timer(150, ev -> doResizeFromEdt());
                t.setRepeats(false);
                t.start();
                forceResize();
            });
        });
    }

    private void doResizeFromEdt() {
        if (!isDisplayable()) return;
        Pointer h = handle;
        if (h == null) return;

        long hwndLong = Native.getComponentID(this);
        if (hwndLong == 0) return;

        RECT rc = new RECT();
        if (!User32.INSTANCE.GetClientRect(new HWND(Pointer.createConstant(hwndLong)), rc)) return;

        int w = rc.right - rc.left;
        int ht = rc.bottom - rc.top;
        if (w <= 0 || ht <= 0) return;
        if (w == lastResizeW && ht == lastResizeH) return;
        if (resizePending) return;

        lastResizeW = w;
        lastResizeH = ht;
        resizePending = true;

        final int fw = w, fht = ht;
        WebView2Thread.getInstance().submitAsync(() -> {
            lib.CometWV2_Resize(h, 0, 0, fw, fht);
            SwingUtilities.invokeLater(() -> {
                resizePending = false;
                if (!isDisplayable()) return;
                long hwnd2 = Native.getComponentID(this);
                if (hwnd2 != 0) {
                    RECT rc2 = new RECT();
                    if (User32.INSTANCE.GetClientRect(new HWND(Pointer.createConstant(hwnd2)), rc2)) {
                        int w2 = rc2.right - rc2.left;
                        int h2 = rc2.bottom - rc2.top;
                        if (w2 > 0 && h2 > 0 && (w2 != fw || h2 != fht)) doResizeFromEdt();
                    }
                }
            });
        });
    }

    public void navigate(String url) {
        if (url == null) return;
        Pointer h = handle;
        if (h == null) {
            this.initialUrl = url;
            return;
        }
        LOG.fine("[WebView2Panel] navigate: " + url);
        WString wurl = new WString(url);
        WebView2Thread.getInstance().submitAsync(() -> lib.CometWV2_Navigate(h, wurl));
    }

    public void goBack() {
        Pointer h = handle;
        if (h == null) return;
        WebView2Thread.getInstance().submitAsync(() -> lib.CometWV2_GoBack(h));
    }

    public void goForward() {
        Pointer h = handle;
        if (h == null) return;
        WebView2Thread.getInstance().submitAsync(() -> lib.CometWV2_GoForward(h));
    }

    public void queryNavState(java.util.function.BiConsumer<Boolean, Boolean> cb) {
        Pointer h = handle;
        if (h == null) return;
        WebView2Thread.getInstance().submitAsync(() -> {
            boolean b = lib.CometWV2_CanGoBack(h), f = lib.CometWV2_CanGoForward(h);
            SwingUtilities.invokeLater(() -> cb.accept(b, f));
        });
    }

    public void reload() {
        Pointer h = handle;
        if (h == null) return;
        WebView2Thread.getInstance().submitAsync(() -> lib.CometWV2_Reload(h));
    }

    public void stop() {
        Pointer h = handle;
        if (h == null) return;
        WebView2Thread.getInstance().submitAsync(() -> lib.CometWV2_Stop(h));
    }

    public boolean isReady() {
        Pointer h = handle;
        if (h == null) return false;
        return WebView2Thread.getInstance().submit(() -> lib.CometWV2_IsReady(h));
    }

    public void forceResize() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::forceResize);
            return;
        }
        lastResizeW = -1;
        lastResizeH = -1;
        resizeDebounce.restart();
    }

    public void lowerNativeFocusSync() {
        long hwndLong = Native.getComponentID(this);
        if (hwndLong == 0) return;
        HWND hwnd = new HWND(Pointer.createConstant(hwndLong));
        WebView2Thread.getInstance().submitAsync(() ->
            User32.INSTANCE.SetFocus(hwnd));
    }

    public void dispose() {
        resizeDebounce.stop();
        Pointer h = handle;
        if (h == null) return;
        handle = null;
        LOG.info("[WebView2Panel] dispose handle=" + h);
        WebView2Thread.getInstance().submitAsync(() -> {
            try {
                lib.CometWV2_Destroy(h);
            } catch (UnsatisfiedLinkError ex) {
                LOG.warning("[WebView2Panel] CometWV2_Destroy not available in native library: " + ex.getMessage());
            }
        });
    }
}