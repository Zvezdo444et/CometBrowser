package zvezdo4et.cometbrowser.native_;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.Ole32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinUser.MSG;
import com.sun.jna.win32.StdCallLibrary;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.logging.Logger;

public final class WebView2Thread {

    private static final Logger LOG = Logger.getLogger(WebView2Thread.class.getName());

    private static final int PM_REMOVE = 0x0001;

    // В JNA User32 нет MsgWaitForMultipleObjects (проверено на 5.13/5.14) — своя обёртка на user32.dll
    private interface User32Ex extends StdCallLibrary {
        User32Ex INSTANCE = Native.load("user32", User32Ex.class);
        int MsgWaitForMultipleObjects(int nCount, Pointer[] pHandles, boolean bWaitAll,
                                      int dwMilliseconds, int dwWakeMask);
    }

    private static final int QS_ALLINPUT = 0x04FF;

    private static volatile WebView2Thread instance;

    private final BlockingQueue<Runnable> taskQueue = new LinkedBlockingQueue<>();
    private final Thread thread;
    private volatile boolean running = true;
    private volatile int threadId;

    private WebView2Thread() {
        thread = new Thread(this::run, "WebView2-STA");
        thread.setDaemon(true);
        thread.start();
    }

    public static WebView2Thread getInstance() {
        if (instance == null) {
            synchronized (WebView2Thread.class) {
                if (instance == null) instance = new WebView2Thread();
            }
        }
        return instance;
    }

    private void run() {
        com.sun.jna.platform.win32.WinNT.HRESULT hr =
                Ole32.INSTANCE.CoInitializeEx(null, Ole32.COINIT_APARTMENTTHREADED);
        threadId = Kernel32.INSTANCE.GetCurrentThreadId();
        LOG.info("CoInitializeEx on WebView2-STA thread: hr=0x" + Integer.toHexString(hr.intValue()));

        try {
            CometWebView2Library.INSTANCE.getClass();
        } catch (Throwable t) {
            LOG.severe("Failed to load CometWebView2.dll: " + t);
            return;
        }

        MSG msg = new MSG();
        while (running) {
            Runnable task;
            while ((task = taskQueue.poll()) != null) {
                runSafely(task);
            }

            while (User32.INSTANCE.PeekMessage(msg, null, 0, 0, PM_REMOVE)) {
                User32.INSTANCE.TranslateMessage(msg);
                User32.INSTANCE.DispatchMessage(msg);
            }

            // спим, пока не придёт оконное сообщение ИЛИ нас не разбудят (макс. 100 мс — страховка)
            User32Ex.INSTANCE.MsgWaitForMultipleObjects(0, null, false, 100, QS_ALLINPUT);
        }
    }

    private void runSafely(Runnable task) {
        try {
            task.run();
        } catch (Throwable t) {
            LOG.severe("Error on WebView2 STA thread: " + t);
            t.printStackTrace();
        }
    }

    public <T> T submit(java.util.function.Supplier<T> task) {
        if (Thread.currentThread() == thread) {
            try {
                return task.get();
            } catch (Throwable t) {
                throw new RuntimeException(t);
            }
        }
        CompletableFuture<T> future = new CompletableFuture<>();
        taskQueue.add(() -> {
            try {
                future.complete(task.get());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        wake();
        try {
            return future.get();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void submitAsync(Runnable task) {
        taskQueue.add(task);
        wake();
    }

    private void wake() {
        int id = threadId;
        if (id != 0) User32.INSTANCE.PostThreadMessage(id, 0 /* WM_NULL */, new WPARAM(0), new LPARAM(0));
    }
}