package com.xyinuke.mcsregioncn;

import android.util.Log;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

public class McsRegionCnModule extends XposedModule {

    private static final String TAG = "McsRegionCN";
    private static final String TARGET_PACKAGE = "com.heytap.mcs";
    private static final String TARGET_CLASS = "ua.a";

    private static final String ID_REGIONMARK_K = "mcs_regionmark_k";
    private static final String ID_REGION_R = "mcs_region_r";

    private static final String[] METHOD_NAMES = {"k", "r"};
    private static final String[] HOOK_IDS = {ID_REGIONMARK_K, ID_REGION_R};

    private final XposedInterface.Hooker cnHooker = chain -> "CN";

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!TARGET_PACKAGE.equals(param.getPackageName())) {
            return;
        }
        log(Log.INFO, TAG, "onPackageReady in " + TARGET_PACKAGE + ", installing hooks");
        installHooks(param.getClassLoader());
    }

    private void installHooks(ClassLoader classLoader) {
        for (int i = 0; i < METHOD_NAMES.length; i++) {
            installHook(classLoader, METHOD_NAMES[i], HOOK_IDS[i]);
        }
    }

    private void installHook(ClassLoader classLoader, String methodName, String hookId) {
        try {
            Class<?> clazz = Class.forName(TARGET_CLASS, false, classLoader);
            Method method = clazz.getDeclaredMethod(methodName);
            if (method.getReturnType() != String.class) {
                log(Log.WARN, TAG, "skip " + TARGET_CLASS + "." + methodName
                        + ": return type is " + method.getReturnType().getName() + ", not String");
                return;
            }
            hook(method)
                    .setId(hookId)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .intercept(cnHooker);
            log(Log.INFO, TAG, "hooked " + TARGET_CLASS + "." + methodName + "() -> \"CN\""
                    + " (id=" + hookId + ")");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "failed to hook " + TARGET_CLASS + "." + methodName
                    + " (id=" + hookId + ")", t);
        }
    }

    @Override
    public boolean onHotReloading(HotReloadingParam param) {
        log(Log.INFO, TAG, "onHotReloading: allow");
        return true;
    }

    @Override
    public void onHotReloaded(HotReloadedParam param) {
        Set<String> replacedIds = new HashSet<>();
        ClassLoader targetClassLoader = null;
        for (XposedInterface.HookHandle handle : param.getOldHookHandles()) {
            String id = handle.getId();
            try {
                if (ID_REGIONMARK_K.equals(id) || ID_REGION_R.equals(id)) {
                    handle.replaceHook(cnHooker);
                    replacedIds.add(id);
                    log(Log.INFO, TAG, "hot reload: replaced hook id=" + id);
                    if (targetClassLoader == null) {
                        targetClassLoader = handle.getExecutable()
                                .getDeclaringClass().getClassLoader();
                    }
                } else {
                    handle.unhook();
                    log(Log.INFO, TAG, "hot reload: unhooked unknown hook id=" + id);
                }
            } catch (Throwable t) {
                log(Log.ERROR, TAG, "hot reload: failed to handle old hook id=" + id, t);
            }
        }
        if (targetClassLoader != null) {
            for (int i = 0; i < HOOK_IDS.length; i++) {
                if (!replacedIds.contains(HOOK_IDS[i])) {
                    log(Log.INFO, TAG, "hot reload: reinstalling missing hook id=" + HOOK_IDS[i]);
                    installHook(targetClassLoader, METHOD_NAMES[i], HOOK_IDS[i]);
                }
            }
        } else if (replacedIds.isEmpty()) {
            log(Log.WARN, TAG, "hot reload: no old hook handles, nothing to replace;"
                    + " hooks will be installed on next process start");
        }
    }
}
