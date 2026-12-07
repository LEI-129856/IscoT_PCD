package iscot.server;

import iscot.events.Event;

import java.io.IOException;
import java.util.List;

public class TopicDispatcher extends Thread {

    private static final int TEMPO_MAXIMO_MS = 5000; // quanto se espera pelas confirmações

    private final EventQueue fila;
    private final ClientRegistry clientes;
    private final AckTracker acks;

    public TopicDispatcher(EventQueue fila, ClientRegistry clientes, AckTracker acks) {
        super("Dispatcher - " + fila.getNome());
        this.fila = fila;
        this.clientes = clientes;
        this.acks = acks;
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

    private void entregar(Event evento) throws InterruptedException {
        List<ClientHandler> destinos = clientes.destinatarios(evento);
        System.out.println("[" + fila.getNome() + "] " + evento + " -> " + destinos.size() + " destinatário(s)");

        // 1. Latch com tantas confirmações quantos os destinatários; registado ANTES de enviar
        ModifiedCountdownLatch latch = new ModifiedCountdownLatch(destinos.size());
        acks.registar(evento.getId(), latch);

        // 2. Envia a todos
        for (ClientHandler destino : destinos) {
            try {
                destino.enviar(evento);
            } catch (IOException e) {
                System.out.println("Não foi possível enviar a " + destino.getDeviceId() + ": " + e.getMessage());
                latch.countdown(); // esse cliente nunca vai confirmar
            }
        }

        // 3. Espera que todos confirmem (ou o tempo acabe)
        latch.await(TEMPO_MAXIMO_MS);
        if (latch.getCount() == 0) {
            System.out.println("[" + fila.getNome() + "] consumido por todos");
        } else {
            System.out.println("[" + fila.getNome() + "] timeout: faltaram " + latch.getCount() + " confirmação(ões)");
        }
        acks.remover(evento.getId());
    }
}