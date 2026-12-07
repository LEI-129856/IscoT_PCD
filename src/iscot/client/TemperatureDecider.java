package iscot.client;

import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.events.AreaTemperatureOrderEvent;
import iscot.events.HumiditySensorEvent;
import iscot.events.SensorEvent;
import iscot.events.TemperatureSensorEvent;

import java.util.EnumMap;
import java.util.Map;

/**
 * Decisor do ar condicionado (secção 1.2 do enunciado).
 *
 * Temperatura (tem prioridade):
 *   > 26 °C -> Frio a 22 °C      < 18 °C -> Aquecimento a 22 °C
 * Humidade do ar (só se o AC não estiver a aquecer nem a arrefecer):
 *   > 70 %  -> Ventilação
 * Caso contrário -> Desligado.
 * Só envia uma ordem quando o modo decidido muda para essa área.
 *
 * Uso: TemperatureDecider IP PORTO Área DECIDER
 */
public class TemperatureDecider extends Decider {

    private static final double LIMITE_QUENTE = 26;
    private static final double LIMITE_FRIO = 18;
    private static final double LIMITE_HUMIDO = 70;
    private static final double TEMPERATURA_ALVO = 22;

    // Estado por área. Só a thread de receção lhes mexe: não precisam de synchronized.
    private final Map<Areas, AirConditioningMode> modoPelaTemperatura = new EnumMap<>(Areas.class);
    private final Map<Areas, Boolean> arHumido = new EnumMap<>(Areas.class);
    private final Map<Areas, AirConditioningMode> ultimoModo = new EnumMap<>(Areas.class);

    public static void main(String[] args) {
        new TemperatureDecider().arrancar(args);
    }

    @Override
    protected void tratarLeitura(SensorEvent leitura) {
        Areas area = leitura.getArea();

        if (leitura instanceof TemperatureSensorEvent) {
            modoPelaTemperatura.put(area, decidirPelaTemperatura(leitura.getValue()));
        } else if (leitura instanceof HumiditySensorEvent) {
            arHumido.put(area, leitura.getValue() > LIMITE_HUMIDO);
        } else {
            return; // luz e humidade do solo não são com este decisor
        }

        AirConditioningMode modo = decidir(area);
        System.out.println("Leitura: " + leitura.getValue() + leitura.getUnit() + " em " + area + " -> AC " + modo);

        if (modo != ultimoModo.get(area)
                && enviar(new AreaTemperatureOrderEvent(getId(), area, modo, TEMPERATURA_ALVO))) {
            ultimoModo.put(area, modo);
        }
    }

    private AirConditioningMode decidirPelaTemperatura(double temperatura) {
        if (temperatura > LIMITE_QUENTE) return AirConditioningMode.Frio;
        if (temperatura < LIMITE_FRIO) return AirConditioningMode.Aquecimento;
        return AirConditioningMode.Desligado;
    }

    /** Junta as duas regras: aquecer/arrefecer ganha; senão ventila se o ar estiver húmido. */
    private AirConditioningMode decidir(Areas area) {
        AirConditioningMode pelaTemperatura =
                modoPelaTemperatura.getOrDefault(area, AirConditioningMode.Desligado);
        if (pelaTemperatura != AirConditioningMode.Desligado) {
            return pelaTemperatura; // já está a aquecer ou a arrefecer: não passa a ventilar
        }
        return arHumido.getOrDefault(area, false) ? AirConditioningMode.Ventilação : AirConditioningMode.Desligado;
    }
}