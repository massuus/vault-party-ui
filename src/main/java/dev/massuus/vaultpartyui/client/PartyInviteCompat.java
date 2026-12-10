package dev.massuus.vaultpartyui.client;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.UUID;

/** Bridges the party-only and unified Vault Hunters invite APIs. */
public final class PartyInviteCompat {
    private static final Class<?> STATE;
    private static final Method HAS_PENDING;
    private static final Method GET_KIND;
    private static final Method GET_NAME;
    private static final Method GET_ID;
    private static final Method CLEAR;
    private static final Method SEND;

    static {
        try {
            Class<?> state;
            Class<?> response;
            Method kind;
            try {
                state = Class.forName("iskallia.vault.client.data.ClientInviteState");
                response = Class.forName("iskallia.vault.network.message.ServerboundInviteResponseMessage");
                kind = state.getMethod("getKind");
            } catch (ClassNotFoundException oldVersion) {
                state = Class.forName("iskallia.vault.client.data.ClientPartyInviteState");
                response = Class.forName("iskallia.vault.network.message.ServerboundPartyInviteResponseMessage");
                kind = null;
            }
            STATE = state;
            GET_KIND = kind;
            HAS_PENDING = STATE.getMethod("hasPendingInvite");
            GET_NAME = STATE.getMethod("getInviterName");
            GET_ID = STATE.getMethod("getInviteId");
            CLEAR = STATE.getMethod("clearInvite");
            SEND = response.getMethod("send", UUID.class, boolean.class);
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private PartyInviteCompat() {
    }

    public static boolean usesUnifiedInvites() {
        return GET_KIND != null;
    }

    public static boolean hasPendingInvite() {
        return (Boolean) invoke(HAS_PENDING)
                && (GET_KIND == null || invoke(GET_KIND) instanceof Enum<?> kind && "PARTY".equals(kind.name()));
    }

    public static String getInviterName() {
        return hasPendingInvite() ? (String) invoke(GET_NAME) : null;
    }

    public static UUID getInviteId() {
        return hasPendingInvite() ? (UUID) invoke(GET_ID) : null;
    }

    public static void clearInvite() {
        if (hasPendingInvite()) {
            invoke(CLEAR);
        }
    }

    public static void send(UUID inviteId, boolean accepted) {
        if (inviteId != null && inviteId.equals(getInviteId())) {
            invoke(SEND, inviteId, accepted);
        }
    }

    private static Object invoke(Method method, Object... arguments) {
        try {
            return method.invoke(null, arguments);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Cannot access Vault Hunters invite API", exception);
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Vault Hunters invite API failed", cause);
        }
    }
}
