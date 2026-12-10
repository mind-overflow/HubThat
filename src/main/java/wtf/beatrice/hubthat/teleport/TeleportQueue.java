package wtf.beatrice.hubthat.teleport;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Owns the requests on the server thread, including requests waiting for a chunk. */
final class TeleportQueue {
    private final Map<UUID, Request> pending = new HashMap<>();

    Request add(UUID playerId, boolean replace, boolean cancelOnMove) {
        if (hasPending(playerId)) {
            if (!replace) return null;
            cancel(playerId);
        }
        Request request = new Request(playerId, cancelOnMove);
        pending.put(playerId, request);
        return request;
    }

    boolean hasPending(UUID playerId) {
        return pending.containsKey(playerId);
    }

    boolean isCurrent(Request request) {
        return pending.get(request.playerId) == request;
    }

    boolean beginPreparation(Request request) {
        if (!isCurrent(request) || request.phase != Phase.WAITING) return false;
        request.phase = Phase.PREPARING_CHUNK;
        request.cancelTimer = null; // The warmup task is the caller; it has already fired.
        return true;
    }

    void setTimer(Request request, Runnable cancel) {
        if (isCurrent(request)) request.cancelTimer = cancel;
        else cancel.run();
    }

    boolean finish(Request request) {
        if (!pending.remove(request.playerId, request)) return false;
        request.cancelTimer();
        return true;
    }

    boolean canCancelOnMove(UUID playerId) {
        Request request = pending.get(playerId);
        return request != null && request.phase == Phase.WAITING && request.cancelOnMove;
    }

    boolean cancel(UUID playerId) {
        Request request = pending.get(playerId);
        return request != null && finish(request);
    }

    void clear() {
        pending.values().forEach(Request::cancelTimer);
        pending.clear();
    }

    private enum Phase { WAITING, PREPARING_CHUNK }

    static final class Request {
        private final UUID playerId;
        private final boolean cancelOnMove;
        private Phase phase = Phase.WAITING;
        private Runnable cancelTimer;

        private Request(UUID playerId, boolean cancelOnMove) {
            this.playerId = playerId;
            this.cancelOnMove = cancelOnMove;
        }

        private void cancelTimer() {
            Runnable cancel = cancelTimer;
            cancelTimer = null;
            if (cancel != null) cancel.run();
        }
    }
}
