package iscot.events;

import iscot.enums.Areas;
import iscot.enums.Status;

/**
 * Fase 8 (extra, secção 2.3): enviada por um atuador depois de processar uma ordem,
 * a dizer ao servidor se a executou (OK) ou não (NOK).
 * O deviceId pedido no enunciado é o senderId do Event: quem envia é o próprio atuador.
 */
public class ReceptionConfirmationMessage extends Event {
    private static final long serialVersionUID = 1L;

    private final String eventId; // ID da ordem a que esta confirmação responde
    private final Status status;

    public ReceptionConfirmationMessage(String deviceId, Areas area, String eventId, Status status) {
        super(deviceId, area);
        this.eventId = eventId;
        this.status = status;
    }

    public String getEventId() {
        return eventId;
    }

    public String getDeviceId() {
        return getSenderId();
    }

    public Status getStatus() {
        return status;
    }

    @Override
    public String toString() {
        return super.toString() + " | confirma " + eventId + ": " + status;
    }
}
