package zvezdo4et.cometbrowser.native_;

import com.sun.jna.WString;

import java.util.logging.Logger;

public final class WebView2GpuConfig {

    private static final Logger LOG = Logger.getLogger(WebView2GpuConfig.class.getName());

    private static final String HIGH_PERFORMANCE_GPU_ARGS =
            "--force_high_performance_gpu --renderer-process-limit=8";

    private static final String DISABLE_GPU_ARGS =
            "--disable-gpu --disable-software-rasterizer --disable-gpu-compositing --renderer-process-limit=8";

    private WebView2GpuConfig() {
    }

    public static void apply(boolean hardwareAccelerationEnabled) {
        try {
            String args = hardwareAccelerationEnabled ? HIGH_PERFORMANCE_GPU_ARGS : DISABLE_GPU_ARGS;
            CometWebView2Library.INSTANCE.CometWV2_SetAdditionalBrowserArguments(new WString(args));
            LOG.info("[WebView2GpuConfig] Hardware acceleration enabled=" + hardwareAccelerationEnabled
                    + " args=" + args);
        } catch (UnsatisfiedLinkError ex) {
            LOG.warning("[WebView2GpuConfig] CometWV2_SetAdditionalBrowserArguments not available: "
                    + ex.getMessage());
        }
    }
}