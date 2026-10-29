package com.ariaplume.es.game.dto;

public class PlayerConnectionRequest {
    private String clientInstanceId;
    private String connectionId;
    public String getClientInstanceId(){return clientInstanceId;}
    public void setClientInstanceId(String value){clientInstanceId=value;}
    public String getConnectionId(){return connectionId;}
    public void setConnectionId(String value){connectionId=value;}
}
