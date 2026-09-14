package zvezdo4et.cometbrowser.native_;

import com.sun.jna.Callback;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.win32.StdCallLibrary;

public interface CometWebView2Library extends StdCallLibrary {

    CometWebView2Library INSTANCE = Native.load(
            NativeLibraryLoader.getLibraryPath(),
            CometWebView2Library.class);

    interface TitleChangedCallback extends Callback {
        void invoke(WString title, Pointer userData);
    }

    interface UrlChangedCallback extends Callback {
        void invoke(WString url, Pointer userData);
    }

    interface LoadingChangedCallback extends Callback {
        void invoke(boolean isLoading, Pointer userData);
    }

    interface DownloadStartedCallback extends Callback {
        void invoke(WString url, WString filePath, long totalBytes, Pointer userData);
    }

    interface DownloadProgressCallback extends Callback {
        void invoke(WString filePath, long bytesReceived, long totalBytes, Pointer userData);
    }

    interface DownloadStateChangedCallback extends Callback {
        void invoke(WString filePath, int state, Pointer userData);
    }

    interface NewWindowRequestedCallback extends Callback {
        void invoke(WString url, Pointer userData);
    }

    interface EnvironmentReadyCallback extends Callback {
        void invoke(Pointer wrapper, boolean success, Pointer userData);
    }

    Pointer CometWV2_CreateEnvironment(WString userDataFolder);

    Pointer CometWV2_CreateEnvironmentAsync(
            WString userDataFolder,
            EnvironmentReadyCallback onReady,
            Pointer userData);

    boolean CometWV2_IsEnvironmentReady(Pointer env);

    void CometWV2_DestroyEnvironment(Pointer env);

    Pointer CometWV2_Create(
            HWND parentHwnd,
            Pointer sharedEnv,
            WString userDataFolder,
            WString initialUrl,
            TitleChangedCallback onTitleChanged,
            UrlChangedCallback onUrlChanged,
            LoadingChangedCallback onLoadingChanged,
            Pointer userData);

    void CometWV2_Navigate(Pointer wv, WString url);

    void CometWV2_Resize(Pointer wv, int x, int y, int w, int h);

    void CometWV2_SetVisible(Pointer wv, boolean visible);

    void CometWV2_GoBack(Pointer wv);

    void CometWV2_GoForward(Pointer wv);

    boolean CometWV2_CanGoBack(Pointer wv);

    boolean CometWV2_CanGoForward(Pointer wv);

    void CometWV2_Reload(Pointer wv);

    void CometWV2_Stop(Pointer wv);

    void CometWV2_Destroy(Pointer wv);

    boolean CometWV2_IsReady(Pointer wv);

    void CometWV2_SetDownloadFolder(Pointer wv, WString folder);

    void CometWV2_SetDownloadCallback(Pointer wv,
                                      DownloadStartedCallback onStarted,
                                      DownloadProgressCallback onProgress,
                                      DownloadStateChangedCallback onStateChanged,
                                      Pointer userData);

    void CometWV2_SetNewWindowCallback(Pointer wv,
                                       NewWindowRequestedCallback callback,
                                       Pointer userData);

    void CometWV2_SetAdditionalBrowserArguments(WString args);
}