package iscot.server;

import iscot.enums.Status;

import java.util.HashMap;
import java.util.Map;

/**
 * Entregas em curso, por ID de evento (fases 7 e 8).
 * Partilhado pelos dois TopicDispatcher e por todas as threads ClientHandler.
 */
public class AckTracker {

    private final Map<String, EntregaPendente> pendentes = new HashMap<>();

    public synchronized void registar(String eventId, EntregaPendente entrega) {
        pendentes.put(eventId, entrega);
    }

    /** Fase 7: ack simples (leituras recebidas pelos decisores). */
    public synchronized void confirmar(String eventId) {
        EntregaPendente entrega = pendentes.get(eventId);
        if (entrega != null) {
            entrega.confirmar();
        }
    }

    /** Fase 8: confirmação de execução de uma ordem, com OK/NOK. */
    public synchronized void confirmar(String eventId, String deviceId, Status status) {
        EntregaPendente entrega = pendentes.get(eventId);
        if (entrega != null) {
            entrega.confirmar(deviceId, status);
        } // se já não existe, chegou depois do timeout: ignora-se
    }

    public synchronized void remover(String eventId) {
        pendentes.remove(eventId);
    }
}