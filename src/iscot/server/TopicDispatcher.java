package iscot.server;

import iscot.events.Event;

import java.io.IOException;
import java.util.List;

/**
 * Thread que entrega os eventos de uma fila (fase 6).
 * Há uma por tópico: tira um evento de cada vez da cabeça da fila e entrega-o
 * a todos os clientes interessados. Se a fila estiver vazia, fica à espera no retirar().
 * Na fase 7 é aqui que se vai esperar pelas confirmações (latch) antes de passar ao seguinte.
 */
public class TopicDispatcher extends Thread {

    private final EventQueue fila;
    private final ClientRegistry clientes;

    public TopicDispatcher(EventQueue fila, ClientRegistry clientes) {
        super("Dispatcher - " + fila.getNome()); // nome da thread, útil no debugger
        this.fila = fila;
        this.clientes = clientes;
    }

    @Override
    public void run() {
        try {
            while (true) {
                Event evento = fila.retirar(); // bloqueia enquanto a fila estiver vazia
                entregar(evento);
            }
        } catch (InterruptedException e) {
            System.out.println("Dispatcher " + fila.getNome() + " terminado");
        }
    }

    /** Entrega um evento a todos os clientes que o subscreveram (tipo e área). */
    private void entregar(Event evento) {
        List<ClientHandler> destinos = clientes.destinatarios(evento); // cópia: envia fora do lock
        System.out.println("[" + fila.getNome() + "] " + evento + " -> " + destinos.size() + " destinatário(s)");
        for (ClientHandler destino : destinos) {
            try {
                destino.enviar(evento);
            } catch (IOException e) {
                // A ligação desse cliente falhou: a thread dele vai detetá-lo e removê-lo da lista
                System.out.println("Não foi possível enviar a " + destino.getDeviceId() + ": " + e.getMessage());
            }
        }
    }
}