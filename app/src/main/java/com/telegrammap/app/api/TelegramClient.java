package com.telegrammap.app.api;

import android.content.Context;
import android.util.Log;

import org.drinkless.tdlib.Client;
import org.drinkless.tdlib.TdApi;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * TDLib 기반 Telegram User API 클라이언트.
 *
 * 사용 흐름:
 *  1. TelegramClient.init(context)
 *  2. TelegramClient.login(phone, codeCallback, passwordCallback, doneCallback)
 *  3. TelegramClient.getChannelMessages(channelId, fromId, limit, callback)
 */
public class TelegramClient {

    private static final String TAG = "TelegramClient";
    private static Client client;
    private static AuthState authState = AuthState.UNKNOWN;
    private static Context appContext;

    public enum AuthState {
        UNKNOWN, WAIT_PHONE, WAIT_CODE, WAIT_PASSWORD, READY, CLOSED
    }

    public interface CodeCallback {
        void onCodeRequired(Runnable submitCode);
        void submitVerificationCode(String code);
    }

    public interface SimpleCallback<T> {
        void onResult(T result);
        void onError(String error);
    }

    // ── 초기화 ──────────────────────────────────────────────────

    public static void init(Context context, String apiId, String apiHash,
                            Consumer<AuthState> stateConsumer) {
        appContext = context.getApplicationContext();

        try {
            Client.execute(new TdApi.SetLogVerbosityLevel(0));
        } catch (Exception ignored) {}

        client = Client.create(update -> {
            if (update instanceof TdApi.UpdateAuthorizationState) {
                handleAuth((TdApi.UpdateAuthorizationState) update, apiId, apiHash, stateConsumer);
            }
        }, null, null);
    }

    private static void handleAuth(TdApi.UpdateAuthorizationState update,
                                   String apiId, String apiHash,
                                   Consumer<AuthState> stateConsumer) {
        TdApi.AuthorizationState state = update.authorizationState;

        if (state instanceof TdApi.AuthorizationStateWaitTdlibParameters) {
            TdApi.TdlibParameters params = new TdApi.TdlibParameters();
            params.databaseDirectory = appContext.getFilesDir().getAbsolutePath() + "/tdlib";
            params.useMessageDatabase = true;
            params.useSecretChats = false;
            params.apiId = Integer.parseInt(apiId);
            params.apiHash = apiHash;
            params.systemLanguageCode = "ko";
            params.deviceModel = "Android";
            params.applicationVersion = "1.0";
            params.enableStorageOptimizer = true;
            client.send(new TdApi.SetTdlibParameters(params), null);

        } else if (state instanceof TdApi.AuthorizationStateWaitPhoneNumber) {
            authState = AuthState.WAIT_PHONE;
            stateConsumer.accept(AuthState.WAIT_PHONE);

        } else if (state instanceof TdApi.AuthorizationStateWaitCode) {
            authState = AuthState.WAIT_CODE;
            stateConsumer.accept(AuthState.WAIT_CODE);

        } else if (state instanceof TdApi.AuthorizationStateWaitPassword) {
            authState = AuthState.WAIT_PASSWORD;
            stateConsumer.accept(AuthState.WAIT_PASSWORD);

        } else if (state instanceof TdApi.AuthorizationStateReady) {
            authState = AuthState.READY;
            stateConsumer.accept(AuthState.READY);

        } else if (state instanceof TdApi.AuthorizationStateClosed) {
            authState = AuthState.CLOSED;
            stateConsumer.accept(AuthState.CLOSED);
        }
    }

    // ── 인증 ─────────────────────────────────────────────────────

    public static void sendPhone(String phoneNumber, SimpleCallback<Void> callback) {
        client.send(new TdApi.SetAuthenticationPhoneNumber(phoneNumber, null), obj -> {
            if (obj instanceof TdApi.Ok) {
                callback.onResult(null);
            } else if (obj instanceof TdApi.Error) {
                callback.onError(((TdApi.Error) obj).message);
            }
        });
    }

    public static void sendCode(String code, SimpleCallback<Void> callback) {
        client.send(new TdApi.CheckAuthenticationCode(code), obj -> {
            if (obj instanceof TdApi.Ok) {
                callback.onResult(null);
            } else if (obj instanceof TdApi.Error) {
                callback.onError(((TdApi.Error) obj).message);
            }
        });
    }

    public static void sendPassword(String password, SimpleCallback<Void> callback) {
        client.send(new TdApi.CheckAuthenticationPassword(password), obj -> {
            if (obj instanceof TdApi.Ok) {
                callback.onResult(null);
            } else if (obj instanceof TdApi.Error) {
                callback.onError(((TdApi.Error) obj).message);
            }
        });
    }

    // ── 메시지 조회 ───────────────────────────────────────────────

    /**
     * 채널의 최신 메시지 가져오기.
     * @param chatId    채널 chat_id (음수 값, 예: -1001234567890)
     * @param fromMsgId 이 ID보다 새로운 메시지만 (0이면 최신)
     * @param limit     최대 개수
     */
    public static void getChatMessages(long chatId, long fromMsgId, int limit,
                                       SimpleCallback<TdApi.Messages> callback) {
        if (authState != AuthState.READY) {
            callback.onError("Not authenticated");
            return;
        }

        client.send(
            new TdApi.GetChatHistory(chatId, fromMsgId, 0, limit, false),
            obj -> {
                if (obj instanceof TdApi.Messages) {
                    callback.onResult((TdApi.Messages) obj);
                } else if (obj instanceof TdApi.Error) {
                    callback.onError(((TdApi.Error) obj).message);
                }
            }
        );
    }

    /**
     * 채널 이름으로 chat_id 검색.
     * username 예: "mychannel" (@mychannel에서 @ 제외)
     */
    public static void searchChat(String username, SimpleCallback<Long> callback) {
        client.send(new TdApi.SearchPublicChat(username), obj -> {
            if (obj instanceof TdApi.Chat) {
                callback.onResult(((TdApi.Chat) obj).id);
            } else if (obj instanceof TdApi.Error) {
                callback.onError(((TdApi.Error) obj).message);
            }
        });
    }

    public static AuthState getAuthState() {
        return authState;
    }

    public static boolean isReady() {
        return authState == AuthState.READY;
    }
}
