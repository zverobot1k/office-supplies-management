package com.office.supplies.android.util;

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.ColorRes;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.office.supplies.android.R;

/**
 * Общие UI-утилиты: сообщения, подтверждения и цвета статусов.
 */
public final class UiUtils {

    private UiUtils() {
    }

    public static void toast(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show();
    }

    public static void showMessage(Context context, String title, String message) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    public static void confirm(Context context, String title, String message, Runnable onConfirm) {
        new AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Подтвердить", (dialog, which) -> onConfirm.run())
                .show();
    }

    @ColorRes
    public static int statusColorRes(String status) {
        if (status == null) {
            return R.color.textSecondary;
        }
        return switch (status) {
            case "NEW" -> R.color.primary;
            case "APPROVED" -> R.color.success;
            case "COMPLETED" -> R.color.success;
            case "REJECTED", "CANCELLED" -> R.color.danger;
            default -> R.color.textSecondary;
        };
    }

    public static int statusColor(Context context, String status) {
        return ContextCompat.getColor(context, statusColorRes(status));
    }
}
