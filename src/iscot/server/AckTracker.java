package iscot.server;

import java.util.HashMap;
import java.util.Map;

public class AckTracker {

    private final Map<String, ModifiedCountdownLatch> pendentes = new HashMap<>();

    public synchronized void registar(String eventId, ModifiedCountdownLatch latch) {
        pendentes.put(eventId, latch);
    }

    public synchronized void confirmar(String eventId) {
        ModifiedCountdownLatch latch = pendentes.get(eventId);
        if (latch != null) {
            latch.countdown();
        }
    }

    public synchronized void remover(String eventId) {
        pendentes.remove(eventId);
    }
}