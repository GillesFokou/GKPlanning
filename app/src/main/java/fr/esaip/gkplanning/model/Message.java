package fr.esaip.gkplanning.model;

public class Message {
    private String senderId;
    private String senderName;
    private String messageText;
    private long timestamp;

    // Constructeur vide obligatoire pour Firebase
    public Message() {}

    public Message(String senderId, String senderName, String messageText, long timestamp) {
        this.senderId = senderId;
        this.senderName = senderName;
        this.messageText = messageText;
        this.timestamp = timestamp;
    }

    public String getSenderId() { return senderId; }
    public String getSenderName() { return senderName; }
    public String getMessageText() { return messageText; }
    public long getTimestamp() { return timestamp; }
}