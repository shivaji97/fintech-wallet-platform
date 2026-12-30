package com.example.notification_service.monitoring;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class RabbitMQQueueResponse {

    private String name;

    private String state;

    private String type;

    private int consumers;

    private int messages;

    @JsonProperty("messages_ready")
    private int messagesReady;

    @JsonProperty("messages_unacknowledged")
    private int messagesUnacknowledged;

    @JsonProperty("message_bytes")
    private long messageBytes;

    private String vhost;
}
