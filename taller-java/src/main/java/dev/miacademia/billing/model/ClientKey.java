package dev.miacademia.billing.model;

/** A client can have several sites, and each one gets its own invoice. */
public class ClientKey {

    private Integer id;
    private String site;

    public ClientKey(Integer id, String site) {
        this.id = id;
        this.site = site;
    }

    public Integer getId() {
        return id;
    }

    public String getSite() {
        return site;
    }

    public boolean equals(Object other) {
        if (!(other instanceof ClientKey)) {
            return false;
        }
        ClientKey key = (ClientKey) other;
        return id.equals(key.id) && site.equals(key.site);
    }

    public String toString() {
        return id + "/" + site;
    }
}
