package iscot.client;

import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.enums.Subscription;
import iscot.enums.Type;
import iscot.events.AreaTemperatureOrderEvent;
import iscot.events.Event;
import iscot.events.TemperatureSensorEvent;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

/**
 * Decisor de climatização (fase 6).
 * Recebe as leituras de temperatura de todas as áreas e decide sozinho o modo do AC
 * de cada área (secção 1.2: "se o termómetro deteta a ultrapassagem de dada temperatura,
 * espoleta a ligação de um ar condicionado, para aquecer ou arrefecer").
 *
 * Regras:
 *   temperatura > 26 °C  -> AC em Frio a 22 °C
 *   temperatura < 18 °C  -> AC em Aquecimento a 22 °C
 *   entre 18 e 26 °C     -> AC Desligado
 * Só envia uma ordem quando a decisão muda para essa área (não repete ordens iguais).
 *
 * Uso: TemperatureDecider IP PORTO Área DECIDER
 */
public class TemperatureDecider {

    private static final double LIMITE_QUENTE = 26;
    private static final double LIMITE_FRIO = 18;
    private static final double TEMPERATURA_ALVO = 22;

    private static ServerConnection ligacao;

    // Último modo enviado para cada área. Só é usado pela thread de receção, por isso
    // não precisa de synchronized (nenhuma outra thread lhe mexe).
    private static final Map<Areas, AirConditioningMode> ultimoModo = new EnumMap<>(Areas.class);

    public static void main(String[] args) {
        if (args.length != 4) {
            System.err.println("Deveria ser: TemperatureDecider IP PORTO Área Tipo");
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
        System.out.println("Decisor de temperatura registado com o ID " + ligacao.getDeviceId());

        // Cada leitura que chega é tratada pela thread de receção
        ligacao.iniciarRececao(TemperatureDecider::tratarLeitura);

        // O main não tem mais nada para fazer, mas não pode terminar: a thread de receção
        // é daemon e morria com ele. Fica à espera até o programa ser fechado.
        try {
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            // terminado
        }
    }

    /** Chamado sempre que chega um evento do servidor. Só trata leituras de temperatura. */
    private static void tratarLeitura(Event evento) {
        if (!(evento instanceof TemperatureSensorEvent)) {
            return; // leituras de luz, humidade, etc. não são com este decisor
        }
        TemperatureSensorEvent leitura = (TemperatureSensorEvent) evento;
        Areas area = leitura.getArea();
        AirConditioningMode modo = decidir(leitura.getValue());

        System.out.println("Leitura: " + leitura.getValue() + " °C em " + area + " -> " + modo);

        if (modo == ultimoModo.get(area)) {
            return; // a decisão não mudou: não repete a ordem
        }

        AreaTemperatureOrderEvent ordem =
                new AreaTemperatureOrderEvent(ligacao.getDeviceId(), area, modo, TEMPERATURA_ALVO);
        try {
            ligacao.enviar(ordem);
            ultimoModo.put(area, modo); // só guarda se a ordem foi mesmo enviada
            System.out.println("Ordem enviada: " + ordem);
        } catch (IOException e) {
            System.err.println("Não foi possível enviar a ordem: " + e.getMessage());
        }
    }

    /** As regras: que modo deve ter o AC para esta temperatura. */
    private static AirConditioningMode decidir(double temperatura) {
        if (temperatura > LIMITE_QUENTE) {
            return AirConditioningMode.Frio;
        } else if (temperatura < LIMITE_FRIO) {
            return AirConditioningMode.Aquecimento;
        } else {
            return AirConditioningMode.Desligado;
        }
    }
}