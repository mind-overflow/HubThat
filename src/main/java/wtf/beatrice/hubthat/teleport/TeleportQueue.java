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

    boolean finish(Request request) {
        return pending.remove(request.playerId, request);
    }

    boolean canCancelOnMove(UUID playerId) {
        Request request = pending.get(playerId);
        return request != null && request.cancelOnMove;
    }

    boolean cancel(UUID playerId) {
        Request request = pending.remove(playerId);
        if (request == null) return false;
        if (request.cancelTimer != null) request.cancelTimer.run();
        return true;
    }

    void clear() {
        for (Request request : pending.values()) {
            if (request.cancelTimer != null) request.cancelTimer.run();
        }
        pending.clear();
    }

    static final class Request {
        private final UUID playerId;
        private final boolean cancelOnMove;
        Runnable cancelTimer;

        private Request(UUID playerId, boolean cancelOnMove) {
            this.playerId = playerId;
            this.cancelOnMove = cancelOnMove;
        }
    }
}
