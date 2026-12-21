package zvezdo4et.cometbrowser.native_;

import com.sun.jna.CallbackReference;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LRESULT;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinUser;

import java.awt.Window;
import java.util.function.BooleanSupplier;

public final class NativeResizeHook {

    private static final int GWL_STYLE = -16, GWLP_WNDPROC = -4;
    private static final int WS_THICKFRAME = 0x00040000, WS_MINIMIZEBOX = 0x00020000, WS_MAXIMIZEBOX = 0x00010000;
    private static final int WM_NCCALCSIZE = 0x0083, WM_NCHITTEST = 0x0084, WM_NCACTIVATE = 0x0086;
    private static final int HTCLIENT = 1, HTLEFT = 10, HTRIGHT = 11, HTTOP = 12, HTTOPLEFT = 13,
            HTTOPRIGHT = 14, HTBOTTOM = 15, HTBOTTOMLEFT = 16, HTBOTTOMRIGHT = 17;
    private static final int SWP_FLAGS = 0x0020 | 0x0002 | 0x0001 | 0x0004 | 0x0010; // FRAMECHANGED|NOMOVE|NOSIZE|NOZORDER|NOACTIVATE

    private final HWND hwnd;
    private final int border;
    private final BooleanSupplier maximized;
    private Pointer oldProc;
    private WinUser.WindowProc newProc;   // ДЕРЖИМ ссылку: иначе GC удалит колбэк и JVM упадёт

    private NativeResizeHook(HWND hwnd, int border, BooleanSupplier maximized) {
        this.hwnd = hwnd;
        this.border = border;
        this.maximized = maximized;
    }

    public static NativeResizeHook install(Window window, int border, BooleanSupplier maximized) {
        HWND h = new HWND(Pointer.createConstant(Native.getWindowID(window)));
        NativeResizeHook hook = new NativeResizeHook(h, border, maximized);
        hook.attach();
        return hook;
    }

    private void attach() {
        User32 u = User32.INSTANCE;
        // 1) Делаем окно "изменяемым" для Windows (без этого HTLEFT и т.п. не запускают ресайз)
        int style = u.GetWindowLong(hwnd, GWL_STYLE);
        u.SetWindowLong(hwnd, GWL_STYLE, style | WS_THICKFRAME | WS_MINIMIZEBOX | WS_MAXIMIZEBOX);

        // 2) Подменяем оконную процедуру
        newProc = (hWnd, msg, wParam, lParam) -> {
            if (msg == WM_NCCALCSIZE) {
                // Клиентская область = всё окно при любом wParam. Иначе в ветке wParam==0
                // DefWindowProc оставляет thick-frame полосу, которую DWM рисует белой
                // при деактивации окна (открытие Настроек/Загрузок) — белые полосы по краям.
                return new LRESULT(0);
            }
            if (msg == WM_NCACTIVATE) {
                return new LRESULT(1);                       // не даём Windows перерисовывать NC-рамку
            }
            if (msg == WM_NCHITTEST && !maximized.getAsBoolean()) {
                int hit = hitTest(lParam.longValue());
                if (hit != HTCLIENT) return new LRESULT(hit);
            }
            return u.CallWindowProc(oldProc, hWnd, msg, wParam, lParam);
        };
        // В JNA 5.14 SetWindowLongPtr принимает Pointer, а не WindowProc/LONG_PTR (проверено javap)
        Pointer prev = u.SetWindowLongPtr(hwnd, GWLP_WNDPROC, CallbackReference.getFunctionPointer(newProc));
        oldProc = prev;

        // 3) Просим Windows пересчитать рамку
        u.SetWindowPos(hwnd, new HWND(Pointer.createConstant(0)), 0, 0, 0, 0, SWP_FLAGS);
    }

    private int hitTest(long lParam) {
        int x = (short) (lParam & 0xFFFF);            // координаты экрана; (short) — чтобы работали отрицательные (второй монитор слева)
        int y = (short) ((lParam >> 16) & 0xFFFF);
        RECT r = new RECT();
        User32.INSTANCE.GetWindowRect(hwnd, r);
        boolean left = x >= r.left && x < r.left + border;
        boolean right = x <= r.right && x > r.right - border;
        boolean top = y >= r.top && y < r.top + border;
        boolean bottom = y <= r.bottom && y > r.bottom - border;
        if (top && left) return HTTOPLEFT;
        if (top && right) return HTTOPRIGHT;
        if (bottom && left) return HTBOTTOMLEFT;
        if (bottom && right) return HTBOTTOMRIGHT;
        if (left) return HTLEFT;
        if (right) return HTRIGHT;
        if (top) return HTTOP;
        if (bottom) return HTBOTTOM;
        return HTCLIENT;
    }
}
