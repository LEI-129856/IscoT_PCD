package iscot.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Servidor central do IscoT (message broker).
 * Fica à escuta num porto e aceita ligações de clientes (uma thread ClientHandler por cliente).
 * Fase 6: os eventos recebidos passam por uma fila por tópico, entregue por um TopicDispatcher.
 */
public class Server {

    public static void main(String[] args) {

        if (args.length != 1) {
            System.err.println("Uso: Server PORTO");
        }

        else {
            int porto = Integer.parseInt(args[0]);
            IdGenerator ids = new IdGenerator(); // partilhado por todas as threads dos clientes
            ClientRegistry clientes = new ClientRegistry(); // Lista dos clientes registados

            // Fase 6: uma fila por tópico, cada uma com a sua thread de entrega
            EventQueue filaLeituras = new EventQueue("LEITURAS"); // SensorEvent: publicados pelos sensores, para os decisores
            EventQueue filaOrdens = new EventQueue("ORDENS");     // HighLevelOrderEvent: publicados pelos decisores, para os atuadores
            new TopicDispatcher(filaLeituras, clientes).start();
            new TopicDispatcher(filaOrdens, clientes).start();


            try (ServerSocket serverSocket = new ServerSocket(porto)) {
                System.out.println("Servidor IscoT à escuta no porto " + porto);

                while (true) {
                    Socket socket = serverSocket.accept(); // bloqueia até um cliente se ligar
                    System.out.println("Nova ligação de " + socket.getRemoteSocketAddress());

                    // Cada cliente tem a sua própria thread; a principal volta logo ao accept()
                    ClientHandler handler = new ClientHandler(socket, ids, clientes, filaLeituras, filaOrdens);
                    handler.start(); // start(), não run(): corre numa thread nova
                }
            } catch (IOException e) {
                System.err.println("Não foi possível abrir o porto " + porto + ". Já está em uso?");
            }
        }
    }
}
