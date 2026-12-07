package iscot.client;

import iscot.enums.Areas;
import iscot.events.AreaLightingOrderEvent;
import iscot.events.LightSensorEvent;
import iscot.events.SensorEvent;

import java.util.EnumMap;
import java.util.Map;

/**
 * Decisor da iluminação (secção 1.2: "se o sensor de luz indica baixa luminosidade
 * numa divisão, o cliente decisor define que se devem ligar as luzes").
 *   luminosidade < 30 % -> lâmpadas ligadas a 80 %
 *   caso contrário      -> lâmpadas desligadas
 * Só envia uma ordem quando a decisão muda para essa área.
 *
 * Uso: LightDecider IP PORTO Área DECIDER
 */
public class LightDecider extends Decider {

    private static final double LIMITE_ESCURO = 30;
    private static final int INTENSIDADE = 80;

    // Última decisão por área (true = luzes ligadas). Só a thread de receção lhe mexe.
    private final Map<Areas, Boolean> ultimaDecisao = new EnumMap<>(Areas.class);

    public static void main(String[] args) {
        new LightDecider().arrancar(args);
    }

    @Override
    protected void tratarLeitura(SensorEvent leitura) {
        if (!(leitura instanceof LightSensorEvent)) {
            return;
        }
        Areas area = leitura.getArea();
        boolean ligar = leitura.getValue() < LIMITE_ESCURO;
        System.out.println("Leitura: luminosidade " + leitura.getValue() + "% em " + area
                + " -> luzes " + (ligar ? "ligadas" : "desligadas"));

        if (!Boolean.valueOf(ligar).equals(ultimaDecisao.get(area))
                && enviar(new AreaLightingOrderEvent(getId(), area, ligar, ligar ? INTENSIDADE : 0))) {
            ultimaDecisao.put(area, ligar);
        }
    }
}