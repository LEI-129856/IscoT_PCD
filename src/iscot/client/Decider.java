package iscot.client;

import iscot.enums.Areas;
import iscot.enums.Subscription;
import iscot.enums.Type;
import iscot.events.HighLevelOrderEvent;
import iscot.events.SensorEvent;

import java.io.IOException;

/**
 * Código comum a todos os decisores (fase 6).
 * Liga-se ao servidor como DECIDER, recebe as leituras dos sensores pela thread de receção
 * e entrega cada uma ao tratarLeitura() da subclasse, que aplica as suas regras.
 * Cada subclasse só tem de dizer que leituras lhe interessam e que ordem enviar.
 */
public abstract class Decider {

    private ServerConnection ligacao;

    /** As regras do decisor: chamado para cada leitura recebida (só pela thread de receção). */
    protected abstract void tratarLeitura(SensorEvent leitura);

    /**
     * Liga ao servidor, arranca a receção e fica à espera até o programa ser fechado.
     * Uso: NomeDoDecisor IP PORTO Área DECIDER
     */
    protected void arrancar(String[] args) {
        String nome = getClass().getSimpleName();
        if (args.length != 4) {
            System.err.println("Deveria ser: " + nome + " IP PORTO Área Tipo");
            return;
        }
        if (!ClientArgs.tipoValido(args[3], Type.DECIDER)) {
            System.err.println("Este programa é um " + Type.DECIDER + ", não um " + args[3] + ".");
            return;
        }

        try {
            ligacao = ServerConnection.ligar(args[0], Integer.parseInt(args[1]),
                    Areas.valueOf(args[2]), args[3], Subscription.SENSOR_READINGS);
        } catch (IOException e) {
            System.err.println("Não foi possível ligar ao servidor: " + e.getMessage());
            return;
        }
        System.out.println(nome + " registado com o ID " + ligacao.getDeviceId());

        ligacao.iniciarRececao(evento -> {
            if (evento instanceof SensorEvent) {
                tratarLeitura((SensorEvent) evento);
            }
        });

        // O decisor não tem janela: sem isto o main acabava e a thread de receção
        // (daemon) morria com ele. Fica à espera até o programa ser fechado.
        try {
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            // terminado
        }
    }

    /** ID atribuído pelo servidor, para usar como senderId das ordens. */
    protected String getId() {
        return ligacao.getDeviceId();
    }

    /**
     * Envia uma ordem ao servidor.
     * @return true se foi enviada (para a subclasse só guardar a decisão nesse caso)
     */
    protected boolean enviar(HighLevelOrderEvent ordem) {
        try {
            ligacao.enviar(ordem);
            System.out.println("Ordem enviada: " + ordem);
            return true;
        } catch (IOException e) {
            System.err.println("Não foi possível enviar a ordem: " + e.getMessage());
            return false;
        }
    }
}