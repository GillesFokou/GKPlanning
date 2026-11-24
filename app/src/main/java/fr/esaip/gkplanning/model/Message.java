
package fr.esaip.gkplanning.model;

public class Message {

    private String senderId;
    private String receiverId;
    private String senderName;
    private String messageText;
    private long timestamp;
    private boolean read;

    public Message() {
        // Constructeur obligatoire pour Firestore
    }

    public Message(String senderId,
                   String receiverId,
                   String senderName,
                   String messageText,
                   long timestamp,
                   boolean read) {
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.senderName = senderName;
        this.messageText = messageText;
        this.timestamp = timestamp;
        this.read = read;
    }

    public String getSenderId() {
        return senderId;
    }

    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }

    public String getReceiverId() {
        return receiverId;
    }

    public void setReceiverId(String receiverId) {
        this.receiverId = receiverId;
    }

    public String getSenderName() {
        return senderName;
    }

    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public String getMessageText() {
        return messageText;
    }

    public void setMessageText(String messageText) {
        this.messageText = messageText;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }
}