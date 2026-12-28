package com.mrikso.kodikdownloader.downloader;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.mrikso.kodikdownloader.R;
import com.mrikso.kodikdownloader.utils.IDMUtil;

public class DownloadFile {

    public static void download(
            Context context,
            DownloaderMode downloaderMode,
            String link,
            String fileName,
            boolean batchMode) {

        switch (downloaderMode) {
            case ADM:
                launchAdm(context, link, fileName, batchMode);
                break;
            case IDM:
                launchIdm(context, link, fileName);
                break;
            case COPY:
                copyToClipboard(context, link, context.getString(R.string.link_copied));
                break;
            case SHARE:
                shareText(context, fileName, link);
                break;
            case PLAYER:
                openInPlayer(context, link, fileName);
                break;
            case BROWSER:
            default:
                openInBrowser(context, link);
                break;
        }
    }

    public static void openInPlayer(Context context, String link, String fileName) {
        if (TextUtils.isEmpty(link)) {
            Toast.makeText(context, R.string.no_player_found, Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = Uri.parse(link);
        String[] mimeTypes = new String[] {"video/*", "application/x-mpegURL", null};
        for (String mime : mimeTypes) {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            if (mime != null) {
                intent.setDataAndType(uri, mime);
            } else {
                intent.setData(uri);
            }
            if (!TextUtils.isEmpty(fileName)) {
                intent.putExtra("title", fileName);
            }
            Intent chooser =
                    Intent.createChooser(intent, context.getString(R.string.open_player_title));
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                ContextCompat.startActivity(context, chooser, null);
                return;
            } catch (ActivityNotFoundException ignored) {
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
        Toast.makeText(context, R.string.no_player_found, Toast.LENGTH_LONG).show();
    }

    private static void launchAdm(
            Context context, String link, String fileName, boolean batchMode) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        boolean installed = false;

        if (isPackageInstalled("com.dv.adm", context.getPackageManager())) {
            intent.setClassName("com.dv.adm", "com.dv.adm.AEditor");
            installed = true;
        } else if (isPackageInstalled("com.dv.get", context.getPackageManager())) {
            intent.setClassName("com.dv.get", "com.dv.get.AEditor");
            installed = true;
        } else if (isPackageInstalled("com.dv.adm.pay", context.getPackageManager())) {
            intent.setClassName("com.dv.adm.pay", "com.dv.adm.pay.AEditor");
            installed = true;
        }

        if (installed) {
            if (batchMode) {
                intent.putExtra("com.dv.get.ACTION_LIST_ADD", link);
            } else {
                intent.putExtra("android.intent.extra.TEXT", link);
                intent.putExtra("com.android.extra.filename", fileName);
            }
            ContextCompat.startActivity(context, intent, null);
        } else {
            Toast.makeText(
                            context,
                            context.getString(R.string.dvget_not_found),
                            Toast.LENGTH_LONG)
                    .show();
            openInBrowser(context, "https://play.google.com/store/apps/details?id=com.dv.adm");
        }
    }

    private static void launchIdm(Context context, String link, String fileName) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
        }
        boolean installed = false;

        if (isPackageInstalled(IDMUtil.PACKAGE_NAME_1DM_PLUS, context.getPackageManager())) {
            installed = true;
            intent.setClassName(
                    IDMUtil.PACKAGE_NAME_1DM_PLUS, IDMUtil.DOWNLOADER_ACTIVITY_NAME_1DM);
        } else if (isPackageInstalled(
                IDMUtil.PACKAGE_NAME_1DM_NORMAL, context.getPackageManager())) {
            installed = true;
            intent.setClassName(
                    IDMUtil.PACKAGE_NAME_1DM_NORMAL, IDMUtil.DOWNLOADER_ACTIVITY_NAME_1DM);
        } else if (isPackageInstalled(IDMUtil.PACKAGE_NAME_1DM_LITE, context.getPackageManager())) {
            installed = true;
            intent.setClassName(
                    IDMUtil.PACKAGE_NAME_1DM_LITE, IDMUtil.DOWNLOADER_ACTIVITY_NAME_1DM);
        }

        if (installed) {
            intent.putExtra(IDMUtil.EXTRA_SECURE_URI, true);
            intent.setData(Uri.parse(link));
            intent.putExtra("title", fileName);
            intent.putExtra("filename", fileName);
            intent.putExtra(IDMUtil.EXTRA_FILENAME, fileName);
            ContextCompat.startActivity(context, intent, null);
        } else {
            Toast.makeText(
                            context,
                            context.getString(R.string.idm_not_found),
                            Toast.LENGTH_LONG)
                    .show();
            openInBrowser(
                    context,
                    "https://play.google.com/store/apps/details?id=idm.internet.download.manager");
        }
    }

    public static void copyToClipboard(Context context, String text, String toastMessage) {
        ClipboardManager clipboard =
                (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("KodikDownloader", text));
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show();
        }
    }

    public static void shareText(Context context, String subject, String text) {
        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/plain");
        if (!TextUtils.isEmpty(subject)) {
            sendIntent.putExtra(Intent.EXTRA_SUBJECT, subject);
        }
        sendIntent.putExtra(Intent.EXTRA_TEXT, text);
        Intent chooser =
                Intent.createChooser(sendIntent, context.getString(R.string.share_link_title));
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ContextCompat.startActivity(context, chooser, null);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    public static void openInBrowser(Context context, String link) {
        Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(link));
        browserIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ContextCompat.startActivity(context, browserIntent, null);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    private static boolean isPackageInstalled(String packageName, PackageManager packageManager) {
        try {
            return packageManager.getApplicationInfo(packageName, 0).enabled;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }
}
