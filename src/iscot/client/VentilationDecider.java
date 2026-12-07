package iscot.client;

import iscot.enums.Areas;
import iscot.events.AreaVentilationOrderEvent;
import iscot.events.HumiditySensorEvent;
import iscot.events.SensorEvent;

import java.util.EnumMap;
import java.util.Map;

/**
 * Decisor da ventilação (secção 1.2: "se o sensor de humidade no ar avisar que o ar está
 * húmido, o agente decisor da ventilação define uma ordem, e os atuadores ligam ventiladores").
 *   humidade do ar > 70 % -> ventiladores ligados
 *   caso contrário        -> ventiladores desligados
 * (O AC em modo Ventilação é decidido pelo TemperatureDecider, que sabe se o AC está
 *  a aquecer ou a arrefecer.)
 * Só envia uma ordem quando a decisão muda para essa área.
 *
 * Uso: VentilationDecider IP PORTO Área DECIDER
 */
public class VentilationDecider extends Decider {

    private static final double LIMITE_HUMIDO = 70;

    // Última decisão por área (true = ventilação ligada). Só a thread de receção lhe mexe.
    private final Map<Areas, Boolean> ultimaDecisao = new EnumMap<>(Areas.class);

    public static void main(String[] args) {
        new VentilationDecider().arrancar(args);
    }

    @Override
    protected void tratarLeitura(SensorEvent leitura) {
        if (!(leitura instanceof HumiditySensorEvent)) {
            return;
        }
        Areas area = leitura.getArea();
        boolean ligar = leitura.getValue() > LIMITE_HUMIDO;
        System.out.println("Leitura: humidade " + leitura.getValue() + "% em " + area
                + " -> ventilação " + (ligar ? "ligada" : "desligada"));

        if (!Boolean.valueOf(ligar).equals(ultimaDecisao.get(area))
                && enviar(new AreaVentilationOrderEvent(getId(), area, ligar))) {
            ultimaDecisao.put(area, ligar);
        }
    }
}