package iscot.client;

import iscot.enums.Areas;
import iscot.events.AreaIrrigationOrderEvent;
import iscot.events.GroundMoistureSensorEvent;
import iscot.events.SensorEvent;

import java.util.EnumMap;
import java.util.Map;

/**
 * Decisor da rega (secção 1.2: "se o sensor de humidade no solo avisar que a terra está seca,
 * o agente decisor da rega define uma ordem de irrigação, e os atuadores ligam a irrigação do jardim").
 *   humidade do solo < 30 % -> rega ligada (zona 1, 10 minutos)
 *   caso contrário          -> rega desligada
 * Só envia uma ordem quando a decisão muda para essa área.
 *
 * Uso: IrrigationDecider IP PORTO Área DECIDER
 */
public class IrrigationDecider extends Decider {

    private static final double LIMITE_SECO = 30;
    private static final int ZONA = 1;
    private static final int DURACAO = 10;

    // Última decisão por área (true = rega ligada). Só a thread de receção lhe mexe.
    private final Map<Areas, Boolean> ultimaDecisao = new EnumMap<>(Areas.class);

    public static void main(String[] args) {
        new IrrigationDecider().arrancar(args);
    }

    @Override
    protected void tratarLeitura(SensorEvent leitura) {
        if (!(leitura instanceof GroundMoistureSensorEvent)) {
            return;
        }
        Areas area = leitura.getArea();
        boolean regar = leitura.getValue() < LIMITE_SECO;
        System.out.println("Leitura: humidade do solo " + leitura.getValue() + "% em " + area
                + " -> rega " + (regar ? "ligada" : "desligada"));

        if (!Boolean.valueOf(regar).equals(ultimaDecisao.get(area))
                && enviar(new AreaIrrigationOrderEvent(getId(), area, regar, ZONA, regar ? DURACAO : 0))) {
            ultimaDecisao.put(area, regar);
        }
    }
}