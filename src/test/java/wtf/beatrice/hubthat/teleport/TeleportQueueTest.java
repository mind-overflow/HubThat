package wtf.beatrice.hubthat.teleport;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeleportQueueTest {
    private final TeleportQueue queue = new TeleportQueue();
    private final UUID playerId = UUID.randomUUID();

    @Test
    void cancelledWarmupCannotConsumeAnImmediateRetry() {
        AtomicInteger cancelled = new AtomicInteger();
        TeleportQueue.Request first = queue.add(playerId, false, true);
        queue.setTimer(first, cancelled::incrementAndGet);

        assertTrue(queue.canCancelOnMove(playerId));
        assertTrue(queue.cancel(playerId));
        TeleportQueue.Request retry = queue.add(playerId, false, true);

        assertEquals(1, cancelled.get());
        assertFalse(queue.isCurrent(first));
        assertFalse(queue.finish(first));
        assertTrue(queue.isCurrent(retry));
        assertTrue(queue.finish(retry));
        assertFalse(queue.hasPending(playerId));
    }

    @Test
    void duplicateIsRejectedButForcedRequestReplacesIt() {
        AtomicInteger cancelled = new AtomicInteger();
        TeleportQueue.Request first = queue.add(playerId, false, true);
        queue.setTimer(first, cancelled::incrementAndGet);
        assertNull(queue.add(playerId, false, false));
        assertTrue(queue.isCurrent(first));

        TeleportQueue.Request forced = queue.add(playerId, true, false);
        assertEquals(1, cancelled.get());
        assertFalse(queue.finish(first));
        assertTrue(queue.isCurrent(forced));
        assertFalse(queue.canCancelOnMove(playerId));
    }

    @Test
    void preparationDisablesMovementCancellationAndFinishCancelsItsTimeout() {
        AtomicInteger cancelled = new AtomicInteger();
        TeleportQueue.Request request = queue.add(playerId, false, true);
        queue.setTimer(request, cancelled::incrementAndGet);

        assertTrue(queue.beginPreparation(request));
        assertFalse(queue.beginPreparation(request));
        assertFalse(queue.canCancelOnMove(playerId));
        assertEquals(0, cancelled.get()); // The countdown already ran.
        queue.setTimer(request, cancelled::incrementAndGet);

        assertTrue(queue.finish(request));
        assertEquals(1, cancelled.get());
        assertFalse(queue.hasPending(playerId));
    }

    @Test
    void shutdownCancelsTimersAndInvalidatesAlreadyDispatchedRequests() {
        AtomicInteger cancelled = new AtomicInteger();
        TeleportQueue.Request preparingChunk = queue.add(playerId, false, false);
        assertTrue(queue.beginPreparation(preparingChunk));
        queue.setTimer(preparingChunk, cancelled::incrementAndGet);
        TeleportQueue.Request waiting = queue.add(UUID.randomUUID(), false, true);
        queue.setTimer(waiting, cancelled::incrementAndGet);

        queue.clear();

        assertEquals(2, cancelled.get());
        assertFalse(queue.finish(preparingChunk));
        assertFalse(queue.beginPreparation(waiting));
    }
}
