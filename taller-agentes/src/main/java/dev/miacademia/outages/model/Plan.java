package dev.miacademia.outages.model;

/** Monthly fee of each plan, in cents. */
public enum Plan {
    BASICO(2400),
    FIBRA(3600),
    NEGOCIO(7200),
    ADSL(3000);

    private final long feeInCents;

    Plan(long feeInCents) {
        this.feeInCents = feeInCents;
    }

    public long feeInCents() {
        return feeInCents;
    }
}
