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

        // 1. Entrega com tantas confirmações quantos os destinatários; registada ANTES de enviar
        EntregaPendente entrega = new EntregaPendente(destinos.size());
        acks.registar(evento.getId(), entrega);

        // 2. Envia a todos
        for (ClientHandler destino : destinos) {
            try {
                destino.enviar(evento);
            } catch (IOException e) {
                System.out.println("Não foi possível enviar a " + destino.getDeviceId() + ": " + e.getMessage());
                entrega.confirmar(); // esse cliente nunca vai confirmar
            }
        }

        // 3. Espera que todos confirmem (ou o tempo acabe) e regista o resultado
        entrega.await(TEMPO_MAXIMO_MS);
        List<String> noks = entrega.getNoks();
        if (entrega.faltam() > 0) {
            System.out.println("[" + fila.getNome() + "] timeout: faltaram " + entrega.faltam() + " confirmação(ões)");
        } else if (!noks.isEmpty()) {
            System.out.println("[" + fila.getNome() + "] concluído com NOK de: " + noks);
        } else {
            System.out.println("[" + fila.getNome() + "] consumido por todos com sucesso");
        }
        acks.remover(evento.getId());
    }
}