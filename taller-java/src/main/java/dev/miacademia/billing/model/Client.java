package dev.miacademia.billing.model;

public class Client {

    private ClientKey key;
    private String name;
    private String contract;

    public ClientKey getKey() {
        return key;
    }

    public void setKey(ClientKey key) {
        this.key = key;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getContract() {
        return contract;
    }

    public void setContract(String contract) {
        this.contract = contract;
    }
}
