package io.openim.android.ouiconversation.util;

import static androidx.core.app.ActivityCompat.startActivityForResult;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

public class WeChatJumpUtils {
    /**
     * 微信跳转工具方法
     * @param context 上下文（Activity/Fragment）
     * @param url 微信专属URL
     */
    public static void openWeChatPayment(Context context, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.setPackage("com.tencent.mm");
            context.startActivity(intent);
            Toast.makeText(context, "已为你打开微信", Toast.LENGTH_LONG).show();
        } catch (ActivityNotFoundException e) {
            e.printStackTrace();
            Toast.makeText(context, "请先安装微信App", Toast.LENGTH_SHORT).show();
        }
    }

    public static void openWeChatScanDirect(Context context) {
        try {
            // 1. 构造与快捷方式一致的Intent
            Intent scanIntent = new Intent();

            // 关键：设置微信快捷方式分发Action（与ADB提取的一致）
            scanIntent.setAction("com.tencent.mm.ui.ShortCutDispatchAction");

            // 关键：指定微信主界面Activity（与ADB提取的一致）
            scanIntent.setComponent(new ComponentName(
                    "com.tencent.mm",  // 微信包名
                    "com.tencent.mm.ui.LauncherUI"  // 微信主界面Activity
            ));

            // 2. 添加扫一扫专属参数（与ADB提取的PersistableBundle一致）
            Bundle extras = new Bundle();
            extras.putBoolean("LauncherUI.From.Scaner.Shortcut", true);
            scanIntent.putExtras(extras);

            // 3. 添加必要的启动Flag（保证独立任务栈启动，与快捷方式行为一致）
            scanIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            // 可选：避免重复创建任务栈
            scanIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

            // 4. 尝试启动Intent
            context.startActivity(scanIntent);

        } catch (ActivityNotFoundException e) {
            // 捕获微信未安装的异常
            e.printStackTrace();
            Toast.makeText(context, "未检测到微信，请先安装", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            // 其他异常（如权限不足、被微信拦截）
            e.printStackTrace();
            Toast.makeText(context, "无法唤起微信扫一扫", Toast.LENGTH_SHORT).show();
        }
    }

    public static void openWeChatScan(Context context) {
        Intent systemScanIntent = new Intent("com.google.zxing.client.android.SCAN");
        systemScanIntent.putExtra("SCAN_MODE", "QR_CODE_MODE");
        try {
            context.startActivity(systemScanIntent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, "未检测到扫码工具", Toast.LENGTH_SHORT).show();
        }
    }
    public static void launchWeChatAlbum(Context context) {
        // 在 Activity 中
        Intent intent = new Intent();
        intent.setComponent(new ComponentName("com.tencent.mm", "com.tencent.mm.ui.LauncherUI"));
        intent.setAction("com.tencent.mm.ui.ShortCutDispatchAction");
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        // 可选：避免重复创建任务栈
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        Bundle extras = new Bundle();
        extras.putString("LauncherUI.switch.tab", "tab_find_friend");
        intent.putExtras(extras);

// 启动（从 Activity）
        context.startActivity(intent);


        try {
            context.startActivity(intent);
        } catch (Exception e) {
            Log.e("LaunchWxAlbum", "startActivity failed", e);
        }
    }


}
