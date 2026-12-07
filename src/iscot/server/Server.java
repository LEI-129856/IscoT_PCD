package iscot.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class Server {

    public static void main(String[] args) {

        if (args.length != 1) {
            System.err.println("Uso: Server PORTO");
        }

        else {
            int porto = Integer.parseInt(args[0]);
            IdGenerator ids = new IdGenerator();
            ClientRegistry clientes = new ClientRegistry();
            AckTracker acks = new AckTracker(); // fase 7: latches dos eventos em entrega

            EventQueue filaLeituras = new EventQueue("LEITURAS");
            EventQueue filaOrdens = new EventQueue("ORDENS");
            new TopicDispatcher(filaLeituras, clientes, acks).start();
            new TopicDispatcher(filaOrdens, clientes, acks).start();

            try (ServerSocket serverSocket = new ServerSocket(porto)) {
                System.out.println("Servidor IscoT à escuta no porto " + porto);

                while (true) {
                    Socket socket = serverSocket.accept();
                    System.out.println("Nova ligação de " + socket.getRemoteSocketAddress());

                    ClientHandler handler = new ClientHandler(socket, ids, clientes, filaLeituras, filaOrdens, acks);
                    handler.start();
                }
            } catch (IOException e) {
                System.err.println("Não foi possível abrir o porto " + porto + ". Já está em uso?");
            }
        }
    }
}