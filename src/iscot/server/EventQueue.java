package iscot.server;

import iscot.events.Event;

import java.util.LinkedList;

/**
 * Fila de eventos de um tópico (fase 6).
 * Feita pelo grupo com synchronized, wait() e notifyAll(), porque o enunciado não deixa
 * usar as filas do java.util.concurrent.
 * Os eventos saem pela ordem em que entraram (FIFO). Não tem capacidade máxima,
 * por isso só quem retira é que pode ter de esperar.
 */
public class EventQueue {

    private final String nome; // só para as mensagens na consola
    private final LinkedList<Event> eventos = new LinkedList<>();

    public EventQueue(String nome) {
        this.nome = nome;
    }

    /**
     * Publicação: põe o evento no fim da fila e acorda quem está à espera.
     * Chamado pelas threads ClientHandler quando um cliente envia um evento.
     */
    public synchronized void publicar(Event evento) {
        eventos.addLast(evento);
        notifyAll(); // acorda o dispatcher, se estiver parado à espera de eventos
    }

    /**
     * Tira o evento da cabeça da fila. Se a fila estiver vazia, espera até chegar um.
     * Chamado pela thread TopicDispatcher deste tópico.
     */
    public synchronized Event retirar() throws InterruptedException {
        while (eventos.isEmpty()) { // while e não if: ao acordar, a fila pode continuar vazia
            wait();                 // liberta o lock enquanto espera
        }
        return eventos.removeFirst();
    }

    /** Número de eventos à espera na fila. */
    public synchronized int tamanho() {
        return eventos.size();
    }

    public String getNome() {
        return nome;
    }
}
