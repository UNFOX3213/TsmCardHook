package com.operit.tsmcardhook;

import android.content.Context;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public class MainHook implements IXposedHookLoadPackage {

    private static final String PKG = "com.miui.tsmclient";
    private static final String TAG = "[TsmCardHook] ";
    private static final String CARD_FILE =
            "/data/user/0/com.miui.tsmclient/files/custom_cardface.png";

    // 正在执行 SlideView 卡面加载（同线程标记）
    private static final ThreadLocal<Boolean> IN_CARD = new ThreadLocal<Boolean>();
    private static boolean sLogged = false;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!PKG.equals(lp.packageName)) return;
        try {
            // 1) SlideView.c(Context, String url, int defaultRes, boolean showName)
            Class<?> slide =
                    XposedHelpers.findClass("com.miui.tsmclient.ui.widget.SlideView", lp.classLoader);
            int n = 0;
            for (Method m : slide.getDeclaredMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (t.length == 4 && t[0] == Context.class && t[1] == String.class
                        && t[2] == int.class && t[3] == boolean.class) {
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            if (p.args[1] instanceof String && !((String) p.args[1]).isEmpty()) {
                                IN_CARD.set(Boolean.TRUE);
                            }
                        }

                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            IN_CARD.remove();
                        }
                    });
                    n++;
                }
            }

            // 2) SlideView.c 在调 Glide.load 之前会先调 h0.i(String) 把 url 包成自己的 GlideUrl，
            //    这里直接把它的返回值换成自定义图片的 byte[]，Glide 走默认 ByteArrayLoader
            Class<?> h0 = XposedHelpers.findClass("com.miui.tsmclient.util.h0", lp.classLoader);
            int h = 0;
            for (Method m : h0.getDeclaredMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (Modifier.isStatic(m.getModifiers()) && t.length == 1 && t[0] == String.class
                        && m.getReturnType() == Object.class) {
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            if (!Boolean.TRUE.equals(IN_CARD.get())) return;
                            if (!(p.args[0] instanceof String) || ((String) p.args[0]).isEmpty()) {
                                return;
                            }
                            try {
                                File f = new File(CARD_FILE);
                                if (!f.exists() || f.length() <= 0) return;
                                byte[] data = readAll(f);
                                if (data != null && data.length > 0) {
                                    p.setResult(data);
                                    if (!sLogged) {
                                        sLogged = true;
                                        XposedBridge.log(TAG + "cardface => custom bytes, "
                                                + data.length + " B");
                                    }
                                }
                            } catch (Throwable e) {
                                XposedBridge.log(TAG + "read custom card failed: " + e);
                            }
                        }
                    });
                    h++;
                }
            }

            XposedBridge.log(TAG + "hooked slide=" + n + " h0=" + h);
        } catch (Throwable e) {
            XposedBridge.log(TAG + "init failed: " + e);
        }
    }

    private static byte[] readAll(File f) throws IOException {
        FileInputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream((int) f.length());
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
            return bo.toByteArray();
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }
}