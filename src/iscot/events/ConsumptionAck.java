package iscot.events;

import iscot.enums.Areas;

public class ConsumptionAck extends Event {
    private static final long serialVersionUID = 1L;
    private final String eventId;

    public ConsumptionAck(String senderId, Areas area, String eventId) {
        super(senderId, area);
        this.eventId = eventId;
    }

    public String getEventId() {
        return eventId;
    }
}