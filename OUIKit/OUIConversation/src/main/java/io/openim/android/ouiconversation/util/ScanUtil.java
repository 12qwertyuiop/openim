package io.openim.android.ouiconversation.util;

import static androidx.core.content.ContextCompat.getSystemService;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import io.openim.android.ouiconversation.util.SimpleRGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Enumeration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ScanUtil: 封装从 ImageView 获取 Bitmap 并异步识别二维码/条码。
 * 使用方式：ScanUtil.getInstance(context).scanImageView(imageView, listener);
 */
public class ScanUtil {
    private static ScanUtil instance;
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Context appCtx;

    private ScanUtil(Context ctx) {
        this.appCtx = ctx.getApplicationContext();
    }

    public static synchronized ScanUtil getInstance(Context ctx) {
        if (instance == null) instance = new ScanUtil(ctx);
        return instance;
    }

    public interface Callback {
        // 在 UI 线程回调识别结果
        void onSuccess(@NonNull String resultText);
        void onNotFound();
        void onError(@NonNull Exception e);
    }



    // 从 ImageView 获取 Bitmap（返回 null 则失败）
    public Bitmap getBitmapFromImageView(ImageView iv) {
        Drawable drawable = iv.getDrawable();
        if (drawable == null) return null;
        if (drawable instanceof BitmapDrawable) {
            return ((BitmapDrawable) drawable).getBitmap();
        }
        int w = drawable.getIntrinsicWidth() > 0 ? drawable.getIntrinsicWidth() : iv.getWidth();
        int h = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : iv.getHeight();
        if (w <= 0 || h <= 0) { w = 500; h = 500; }
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
        drawable.draw(canvas);
        return bitmap;
    }

    // 异步解码 Bitmap
    public void decodeBitmapAsync(final Bitmap bitmap, final Callback cb) {
        if (bitmap == null) {
            if (cb != null) cb.onError(new IllegalArgumentException("bitmap is null"));
            return;
        }
        exec.execute(() -> {
            try {
                int width = bitmap.getWidth();
                int height = bitmap.getHeight();
                int[] pixels = new int[width * height];
                bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
                SimpleRGBLuminanceSource source = new SimpleRGBLuminanceSource(width, height, pixels);
                BinaryBitmap binaryBitmap = new BinaryBitmap(new HybridBinarizer(source));
                Result result = new MultiFormatReader().decode(binaryBitmap);
                final String text = result.getText();
                runOnUiThread(() -> {
                    if (cb != null) cb.onSuccess(text);
                });
            } catch (NotFoundException nf) {
                runOnUiThread(() -> {
                    if (cb != null) cb.onNotFound();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (cb != null) cb.onError(e);
                });
            }
        });
    }

    // 便捷：直接对 ImageView 执行识别并默认处理结果（UI 线程）
    // activity 用于启动浏览器或显示对话框；wxpHandler 可为 null（则复制到剪贴板）
    public void scanImageViewAndHandle(ImageView iv, Context context) {
        Bitmap bmp = getBitmapFromImageView(iv);
        if (bmp == null) {
            Toast.makeText(context, "无法获取图片", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(context, "正在识别...", Toast.LENGTH_SHORT).show();
        decodeBitmapAsync(bmp, new Callback() {
            @Override
            public void onSuccess(@NonNull String resultText) {
                handleScanResult(resultText, context);
            }

            @Override
            public void onNotFound() {
                Toast.makeText(context, "未识别到二维码/条码", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(@NonNull Exception e) {
                Toast.makeText(context, "识别出错", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // 识别结果默认处理：https/http 用浏览器，wxp 交给 wxpHandler（或复制），其它展示并可复制
    private void handleScanResult(String scanned, Context context) {
        if (scanned == null || scanned.trim().isEmpty()) {
            Toast.makeText(context, "识别结果为空", Toast.LENGTH_SHORT).show();
            return;
        }
        scanned = scanned.trim();
        if (scanned.startsWith("https://") || scanned.startsWith("http://")|| scanned.startsWith("HTTPS://")|| scanned.startsWith("HTTP://")) {
            try {
                Intent viewIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(scanned));
                viewIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(viewIntent);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(context, "未找到可用浏览器", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (scanned.startsWith("wxp://")) {
                WeChatJumpUtils.openWeChatScanDirect(context);
            return;
        }
        // 其它文本：弹窗显示并可复制
        showTextDialog(context, scanned);
    }

    private void runOnUiThread(Runnable r) {
        if (appCtx instanceof Activity) {
            ((Activity) appCtx).runOnUiThread(r);
        } else {
            // fallback: post to main looper
            android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
            h.post(r);
        }
    }

    // 可实现自定义处理 wxp 的接口
    public interface WxpHandler {
        void onWxpUri(@NonNull String wxpUri);
    }
    /**
     * 显示文本内容的弹窗
     */
    private void showTextDialog(Context context, String content) {
        // 创建一个 TextView 来显示内容，增加一点内边距让看起来舒服点
        android.widget.TextView textView = new android.widget.TextView(context);
        textView.setText(content);
        textView.setTextIsSelectable(true); // 允许长按选择文字
        textView.setTextSize(16);
        textView.setPadding(50, 30, 50, 30); // px单位，如果觉得小可以用 dp2px 转换
        textView.setTextColor(android.graphics.Color.BLACK);

        new android.app.AlertDialog.Builder(context)
            .setTitle("扫描结果")
            .setView(textView)
            .setPositiveButton("复制", (dialog, which) -> {
                // 复制到剪贴板
                android.content.ClipboardManager cm = (android.content.ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                android.content.ClipData clip = android.content.ClipData.newPlainText("ScanResult", content);
                if (cm != null) {
                    cm.setPrimaryClip(clip);
                    Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("关闭", null) // 点击关闭直接消失
            .show();
    }

    // 释放资源（可在 Application.onTerminate 或 Activity.onDestroy 调用）
    public void shutdown() {
        exec.shutdownNow();
    }
    public void isvpn(Context context) throws SocketException {
        try {
            Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();
            while (networkInterfaces.hasMoreElements()) {
                String name = networkInterfaces.nextElement().getName();
                Toast.makeText(context, name, Toast.LENGTH_SHORT).show();
                if (name.equals("tun0") || name.equals("ppp0")) {
                    Toast.makeText(context, "vpnn!!!", Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
