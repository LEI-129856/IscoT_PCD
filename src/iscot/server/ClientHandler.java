package iscot.server;

import iscot.enums.Areas;
import iscot.enums.Subscription;
import iscot.enums.Type;
import iscot.events.ConsumptionAck;
import iscot.events.Event;
import iscot.events.RegistrationEvent;
import iscot.events.RegistrationReply;
import iscot.events.HighLevelOrderEvent;
import iscot.events.SensorEvent;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import iscot.events.ReceptionConfirmationMessage;

public class ClientHandler extends Thread {

    private final Socket socket;
    private final String endereco;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    private final IdGenerator ids;
    private final ClientRegistry clientes;
    private final EventQueue filaLeituras;
    private final EventQueue filaOrdens;
    private final AckTracker acks; // fase 7

    private String deviceId;
    private Type tipo;
    private Areas area;
    private Subscription subscription;

    public ClientHandler(Socket socket, IdGenerator ids, ClientRegistry clientes, EventQueue filaLeituras, EventQueue filaOrdens, AckTracker acks) {
        this.socket = socket;
        this.ids = ids;
        this.clientes = clientes;
        this.filaLeituras = filaLeituras;
        this.filaOrdens = filaOrdens;
        this.acks = acks;
        this.endereco = socket.getRemoteSocketAddress().toString();
    }

    @Override
    public void run() {
        try {
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());

            if (!registar()) {
                return;
            }

            while (true) {
                Object recebido = in.readObject();
                if (recebido instanceof ConsumptionAck) {
                    acks.confirmar(((ConsumptionAck) recebido).getEventId()); // fase 7: countdown no latch
                } else if (recebido instanceof ReceptionConfirmationMessage) {
                    confirmacao((ReceptionConfirmationMessage) recebido); // fase 8
                } else if (recebido instanceof Event) {
                    publicar((Event) recebido);
                } else {
                    System.out.println("Ignorado objeto que não é um Event, de " + deviceId + ": " + recebido);
                }
            }

        } catch (EOFException e) {
            System.out.println("Cliente " + (deviceId != null ? deviceId : endereco) + " desligou-se");
        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Erro com o cliente " + (deviceId != null ? deviceId : endereco) + ": " + e.getMessage());
        } finally {
            clientes.remover(this);
            try {
                socket.close();
            } catch (IOException e) {
                // já estava fechado
            }
        }
    }

    private boolean registar() throws IOException, ClassNotFoundException {
        Object primeiro = in.readObject();

        if (!(primeiro instanceof RegistrationEvent)) {
            return recusar("O primeiro objeto tem de ser um RegistrationEvent");
        }
        RegistrationEvent registo = (RegistrationEvent) primeiro;

        Type tipoRecebido;
        try {
            tipoRecebido = Type.valueOf(registo.getClientType());
        } catch (IllegalArgumentException e) {
            return recusar("Tipo de dispositivo desconhecido: " + registo.getClientType());
        }
        if (tipoRecebido == Type.DWC) {
            return recusar("Tipo de dispositivo não suportado: DWC");
        }

        Subscription sub = registo.getSubscription();
        if (!subscricaoValida(tipoRecebido, sub)) {
            return recusar("Subscrição " + sub + " inválida para um " + tipoRecebido);
        }

        tipo = tipoRecebido;
        area = registo.getArea();
        subscription = sub;
        deviceId = ids.novoId(tipo);
        out.writeObject(RegistrationReply.aceite(deviceId));
        out.flush();
        clientes.adicionar(this);
        System.out.println("Registado " + deviceId + " (" + tipo + " em " + area
                + ", subscreve " + subscription + ") a partir de " + endereco);
        return true;
    }

    private void publicar(Event evento) {
        if (tipo == Type.SENSOR && evento instanceof SensorEvent) {
            filaLeituras.publicar(evento);
        } else if (tipo == Type.DECIDER && evento instanceof HighLevelOrderEvent) {
            filaOrdens.publicar(evento);
        } else {
            System.out.println("Ignorado: um " + tipo + " não pode publicar " + evento.getClass().getSimpleName()
                    + " (de " + deviceId + ")");
        }
    }

    /** Fase 8: confirmação de execução de uma ordem. Só os atuadores podem confirmar. */
    private void confirmacao(ReceptionConfirmationMessage c) {
        if (tipo != Type.ACTUATOR) {
            System.out.println("Ignorada confirmação de " + deviceId + ": não é um atuador");
            return;
        }
        System.out.println("Confirmação de " + deviceId + ": " + c.getStatus());
        acks.confirmar(c.getEventId(), deviceId, c.getStatus());
    }

    public synchronized void enviar(Event evento) throws IOException {
        out.writeObject(evento);
        out.flush();
        out.reset();
    }

    private boolean subscricaoValida(Type tipo, Subscription sub) {
        switch (tipo) {
            case SENSOR:   return sub == Subscription.NONE;
            case ACTUATOR: return sub.isOrdem();
            case DECIDER:  return sub == Subscription.SENSOR_READINGS;
            default:       return false;
        }
    }

    private boolean recusar(String motivo) throws IOException {
        out.writeObject(RegistrationReply.recusado(motivo));
        out.flush();
        System.out.println("Registo recusado de " + endereco + ": " + motivo);
        return false;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public Areas getArea() {
        return area;
    }

    public Subscription getSubscription() {
        return subscription;
    }
}