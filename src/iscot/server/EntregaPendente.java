package iscot.server;

import iscot.enums.Status;

import java.util.ArrayList;
import java.util.List;

/**
 * Fase 8: um evento que está a ser entregue pelo TopicDispatcher.
 * Junta o latch da fase 7 (quantas confirmações faltam) com a lista
 * dos atuadores que responderam NOK.
 *
 * Partilhada entre a thread do dispatcher (que espera e lê o resultado)
 * e as threads ClientHandler (que entregam as confirmações).
 */
public class EntregaPendente {

    private final ModifiedCountdownLatch latch;
    private final List<String> noks = new ArrayList<>(); // deviceId de quem respondeu NOK

    public EntregaPendente(int destinatarios) {
        this.latch = new ModifiedCountdownLatch(destinatarios);
    }

    /** Ack simples (fase 7) ou envio falhado: só conta uma resposta. */
    public void confirmar() {
        latch.countdown();
    }

    /**
     * Confirmação de execução de um atuador (fase 8).
     * Guarda o NOK ANTES do countdown: quando o latch chega a 0 e o dispatcher
     * acorda, a lista já tem de estar completa.
     */
    public void confirmar(String deviceId, Status status) {
        if (status == Status.NOK) {
            synchronized (this) {
                noks.add(deviceId);
            }
        }
        latch.countdown();
    }

    /**
     * Espera pelas confirmações, no máximo waitPeriod ms.
     * NÃO é synchronized: se fosse, o dispatcher ficava com o lock desta
     * entrega durante a espera e as confirmações nunca conseguiam entrar.
     */
    public void await(int waitPeriod) throws InterruptedException {
        latch.await(waitPeriod);
    }

    /** Quantas confirmações ainda faltam (0 = todos responderam). */
    public int faltam() {
        return latch.getCount();
    }

    /** Cópia da lista dos NOK, para o dispatcher a ler sem mexer na original. */
    public synchronized List<String> getNoks() {
        return new ArrayList<>(noks);
    }
}