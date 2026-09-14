package zvezdo4et.cometbrowser.native_;

import com.sun.jna.WString;

import java.util.logging.Logger;

public final class WebView2GpuConfig {

    private static final Logger LOG = Logger.getLogger(WebView2GpuConfig.class.getName());

    private static final String HIGH_PERFORMANCE_GPU_ARGS =
            "--force_high_performance_gpu --renderer-process-limit=4 --disable-background-networking";

    private static final String DISABLE_GPU_ARGS =
            "--disable-gpu --disable-software-rasterizer --disable-gpu-compositing --renderer-process-limit=3 --disable-background-networking";

    private static final String INTEGRATED_GPU_ARGS =
            "--renderer-process-limit=3 --disable-background-networking --disable-features=Translate,OptimizationHints,BackForwardCache";

    private WebView2GpuConfig() {
    }

    public static void apply(boolean hardwareAccelerationEnabled) {
        try {
            boolean hasDedicatedGpu = GpuDetector.hasDedicatedGpu();
            String args;
            if (!hasDedicatedGpu) {
                args = INTEGRATED_GPU_ARGS;
            } else if (hardwareAccelerationEnabled) {
                args = HIGH_PERFORMANCE_GPU_ARGS;
            } else {
                args = DISABLE_GPU_ARGS;
            }
            CometWebView2Library.INSTANCE.CometWV2_SetAdditionalBrowserArguments(new WString(args));
            LOG.info("[WebView2GpuConfig] hasDedicatedGpu=" + hasDedicatedGpu
                    + " hardwareAccelerationEnabled=" + hardwareAccelerationEnabled
                    + " args=" + args);
        } catch (UnsatisfiedLinkError ex) {
            LOG.warning("[WebView2GpuConfig] CometWV2_SetAdditionalBrowserArguments not available: "
                    + ex.getMessage());
        }
    }
}