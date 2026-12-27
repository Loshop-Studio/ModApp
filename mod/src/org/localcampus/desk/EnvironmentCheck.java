package org.localcampus.desk;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.os.UserManager;
import java.util.List;
import java.util.Locale;

/** Compatibility check only. Never calls, changes or removes a management client. */
final class EnvironmentCheck {
    static String restriction(Context c) {
        try {
            UserManager users = c.getSystemService(UserManager.class);
            DevicePolicyManager policy = c.getSystemService(DevicePolicyManager.class);
            if (Build.VERSION.SDK_INT >= 30 && ((users != null && users.isManagedProfile()) ||
                    (policy != null && policy.isOrganizationOwnedDeviceWithManagedProfile()))) {
                return "此用户或设备由组织管理";
            }
            if (policy != null) {
                List<ComponentName> active = policy.getActiveAdmins();
                if (active != null) for (ComponentName admin : active) {
                    String id = admin.getPackageName();
                    if (policy.isDeviceOwnerApp(id) || policy.isProfileOwnerApp(id)) {
                        return "此设备或工作资料已设置管理方";
                    }
                }
            }
            List<ApplicationInfo> visible = c.getPackageManager().getInstalledApplications(0);
            if (visible.isEmpty()) return "无法确认设备管理状态";
            for (ApplicationInfo app : visible) {
                if (app.packageName.toLowerCase(Locale.ROOT).contains("linspirer")) {
                    return "检测到 Linspirer，晴屿桌面不适用于此设备";
                }
            }
            return null;
        } catch (RuntimeException unavailable) {
            return "系统暂时无法确认设备管理状态";
        }
    }
}
