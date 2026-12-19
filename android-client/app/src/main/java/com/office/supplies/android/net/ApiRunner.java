package com.office.supplies.android.net;

import android.os.Handler;
import android.os.Looper;

import com.google.gson.JsonParseException;
import com.office.supplies.android.model.ApiModels;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;

/**
 * Выполняет сетевые вызовы вне главного UI-потока и возвращает результат в main thread.
 */
public final class ApiRunner {

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private ApiRunner() {
    }

    public interface Callback<T> {
        void onSuccess(T data);

        void onError(String message, int code);
    }

    public interface Task<T> {
        T run() throws Exception;
    }

    public static final class ApiException extends Exception {
        private final int code;

        public ApiException(String message, int code) {
            super(message);
            this.code = code;
        }

        public int getCode() {
            return code;
        }
    }

    /**
     * Асинхронный вызов Retrofit. Можно вызывать только из main thread.
     */
    public static <T> void call(Call<T> call, Callback<T> callback) {
        EXECUTOR.execute(() -> {
            try {
                T result = execute(call);
                MAIN.post(() -> callback.onSuccess(result));
            } catch (ApiException exception) {
                MAIN.post(() -> callback.onError(exception.getMessage(), exception.getCode()));
            } catch (RuntimeException exception) {
                MAIN.post(() -> callback.onError("Непредвиденная ошибка приложения.", 0));
            }
        });
    }

    /**
     * Фоновая задача (например, многошаговое сохранение или файловый ввод-вывод).
     */
    public static <T> void task(Task<T> task, Callback<T> callback) {
        EXECUTOR.execute(() -> {
            try {
                T result = task.run();
                MAIN.post(() -> callback.onSuccess(result));
            } catch (ApiException exception) {
                MAIN.post(() -> callback.onError(exception.getMessage(), exception.getCode()));
            } catch (Exception exception) {
                String message = exception.getMessage();
                MAIN.post(() -> callback.onError(
                        message == null || message.isBlank() ? "Не удалось выполнить операцию." : message, 0));
            }
        });
    }

    public static void background(Runnable runnable) {
        EXECUTOR.execute(runnable);
    }

    /**
     * Синхронное выполнение. Вызывать только из фонового потока/задачи.
     */
    public static <T> T execute(Call<T> call) throws ApiException {
        try {
            Response<T> response = call.execute();
            if (response.isSuccessful()) {
                return response.body();
            }
            throw new ApiException(parseError(response), response.code());
        } catch (IOException exception) {
            throw new ApiException(networkMessage(exception), 0);
        }
    }

    private static String parseError(Response<?> response) {
        int code = response.code();
        String raw = null;
        ResponseBody errorBody = response.errorBody();
        if (errorBody != null) {
            try {
                raw = errorBody.string();
            } catch (IOException ignored) {
                raw = null;
            }
        }
        if (raw != null && !raw.isBlank()) {
            try {
                ApiModels.ProblemDetail problem = ApiClient.gson()
                        .fromJson(raw, ApiModels.ProblemDetail.class);
                if (problem != null) {
                    StringBuilder message = new StringBuilder();
                    if (problem.detail != null && !problem.detail.isBlank()) {
                        message.append(problem.detail);
                    } else if (problem.title != null && !problem.title.isBlank()) {
                        message.append(problem.title);
                    }
                    Map<String, String> errors = problem.errors;
                    if (errors != null && !errors.isEmpty()) {
                        String first = errors.values().iterator().next();
                        if (first != null && !first.isBlank()) {
                            if (message.length() > 0) {
                                message.append(" ");
                            }
                            message.append(first);
                        }
                    }
                    if (message.length() > 0) {
                        return message.toString();
                    }
                }
            } catch (JsonParseException ignored) {
                // тело ошибки не является Problem Details
            }
        }
        return switch (code) {
            case 401 -> "Неверный логин или пароль.";
            case 403 -> "Недостаточно прав для выполнения операции.";
            case 404 -> "Объект не найден.";
            case 409 -> "Конфликт данных: запись уже изменена.";
            default -> "Ошибка сервера (код " + code + ").";
        };
    }

    private static String networkMessage(IOException exception) {
        if (exception instanceof SocketTimeoutException) {
            return "Сервер не ответил вовремя. Повторите попытку.";
        }
        if (exception instanceof UnknownHostException || exception instanceof ConnectException) {
            return "Нет соединения с сервером. Проверьте, что backend запущен.";
        }
        return "Ошибка сети: " + (exception.getMessage() == null ? "проверьте подключение" : exception.getMessage());
    }
}
